package com.cargem.crm.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.crm.api.WhatsAppGateway;
import com.cargem.crm.api.WhatsAppGateway.Fetched;
import com.cargem.crm.api.WhatsAppInbox;
import com.cargem.identity.api.IdentityPort;
import com.cargem.platform.api.FileStorage;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.io.InputStream;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The photos, voice notes, videos and documents customers send on WhatsApp (ADR-161). Each is
 * fetched from Meta after its message is saved, checked by content and kept by {@link FileStorage},
 * and opened only by who may read the chat.
 */
@Service
public class WhatsAppMediaService {

  private static final Logger log = LoggerFactory.getLogger(WhatsAppMediaService.class);
  private static final String ENTITY = "LEAD_MESSAGE";
  private static final int BATCH = 5;

  /** How long Meta keeps a customer's file. */
  private static final Duration KEPT_BY_META = Duration.ofDays(7);

  /** Longer than fetching one file can take, so that two servers never fetch the same one. */
  private static final Duration CLAIM = Duration.ofMinutes(5);

  /** One opening is noted once: a player asks for its file in many parts, a page for each photo. */
  private static final Duration ONE_OPENING = Duration.ofHours(1);

  private static final DateTimeFormatter SENT =
      DateTimeFormatter.ofPattern("yyyy-MM-dd HHmm").withZone(ZoneId.of("Europe/London"));

  private record Waiting(
      long messageId, String mediaId, String mime, String name, int attempts, Instant sentAt) {}

  /** A file to send to the caller. */
  public record Download(String name, String mime, long size, Content content) {}

  /** Opens the file again for each part a player asks for. */
  @FunctionalInterface
  public interface Content {
    InputStream open();
  }

  private final WhatsAppGateway gateway;
  private final FileStorage storage;
  private final LeadService leads;
  private final IdentityPort identity;
  private final AuditPort audit;
  private final JdbcTemplate jdbc;
  private final TransactionTemplate tx;
  private final Clock clock;

  public WhatsAppMediaService(
      WhatsAppGateway gateway,
      FileStorage storage,
      LeadService leads,
      IdentityPort identity,
      AuditPort audit,
      JdbcTemplate jdbc,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.gateway = gateway;
    this.storage = storage;
    this.leads = leads;
    this.identity = identity;
    this.audit = audit;
    this.jdbc = jdbc;
    this.tx = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  /** Notes a new message's file, in the message's own transaction. */
  void expect(long messageId, long dealership, WhatsAppInbox.Attached file, Instant now) {
    jdbc.update(
        "INSERT INTO whatsapp_media (message_id, dealership_id, wa_media_id, mime_declared,"
            + " file_name, next_attempt_at) VALUES (?, ?, ?, ?, ?, ?)",
        messageId,
        dealership,
        file.mediaId(),
        file.mimeType(),
        file.name(),
        Timestamp.from(now));
  }

  int fetchWaiting(long dealership) {
    Instant now = clock.instant();
    jdbc.update(
        "UPDATE whatsapp_media f SET state = 'LOST' FROM lead_messages m WHERE m.id = f.message_id"
            + " AND f.dealership_id = ? AND f.state = 'WAITING' AND m.occurred_at < ?",
        dealership,
        Timestamp.from(now.minus(KEPT_BY_META)));
    if (!gateway.canFetch()) {
      return 0;
    }
    int kept = 0;
    for (Waiting file : claim(dealership, now)) {
      kept += keep(dealership, file) ? 1 : 0;
    }
    return kept;
  }

  long waiting(long dealership) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM whatsapp_media WHERE dealership_id = ? AND state = 'WAITING'",
        Long.class,
        dealership);
  }

  private List<Waiting> claim(long dealership, Instant now) {
    return jdbc.query(
        "UPDATE whatsapp_media SET attempts = attempts + 1, next_attempt_at = ?"
            + " WHERE message_id IN (SELECT message_id FROM whatsapp_media WHERE dealership_id = ?"
            + "   AND state = 'WAITING' AND next_attempt_at <= ? ORDER BY next_attempt_at LIMIT "
            + BATCH
            + " FOR UPDATE SKIP LOCKED)"
            + " RETURNING message_id, wa_media_id, mime_declared, file_name, attempts,"
            + "   (SELECT m.occurred_at FROM lead_messages m WHERE m.id = message_id)",
        (rs, i) ->
            new Waiting(
                rs.getLong(1),
                rs.getString(2),
                rs.getString(3),
                rs.getString(4),
                rs.getInt(5),
                rs.getTimestamp(6).toInstant()),
        Timestamp.from(now.plus(CLAIM)),
        dealership,
        Timestamp.from(now));
  }

  /** Asks Meta outside a transaction, then keeps the file and says so in one. */
  private boolean keep(long dealership, Waiting file) {
    Fetched fetched = gateway.fetch(file.mediaId());
    switch (fetched.outcome()) {
      case FETCHED -> {
        try {
          return Boolean.TRUE.equals(
              tx.execute(
                  s -> {
                    FileStorage.Stored stored =
                        storage.storeReceived(
                            dealership, fetched.content(), nameOf(file), file.mime());
                    int held =
                        jdbc.update(
                            "UPDATE whatsapp_media SET state = 'SAVED', stored_file_id = ?"
                                + " WHERE message_id = ?",
                            stored.id(),
                            file.messageId());
                    if (held == 0) {
                      // The chat was deleted while the file was on its way (ADR-170).
                      storage.erase(stored.id());
                    }
                    return held > 0;
                  }));
        } catch (DomainException ex) {
          log.info(
              "WhatsApp: the file of message {} is not kept: {}", file.messageId(), ex.errorCode());
          settle(file, "REFUSED");
        }
      }
      case TOO_LARGE -> settle(file, "REFUSED");
      case NOT_NOW -> {
        // 10 seconds, then 20, 40 and so on up to an hour, for as long as Meta keeps the file.
        Duration wait = Duration.ofSeconds(Math.min(3600L, 5L << Math.min(file.attempts(), 12)));
        jdbc.update(
            "UPDATE whatsapp_media SET next_attempt_at = ? WHERE message_id = ?",
            Timestamp.from(clock.instant().plus(wait)),
            file.messageId());
      }
    }
    return false;
  }

  private void settle(Waiting file, String state) {
    jdbc.update(
        "UPDATE whatsapp_media SET state = ? WHERE message_id = ?", state, file.messageId());
  }

  private static String nameOf(Waiting file) {
    return file.name() == null ? "WhatsApp " + SENT.format(file.sentAt()) : file.name();
  }

  /**
   * EP-WA-012: the file of a message on a lead the caller may open, or in a chat that waits, for
   * those who may match it. Anything else is not found.
   */
  @Transactional
  public Download open(long messageId) {
    record Found(long id, String name, String mime, long size, Long owner, Long chatOwner) {}
    Found f =
        jdbc
            .query(
                "SELECT s.id, s.original_filename, s.mime_detected, s.size_bytes,"
                    + " l.assigned_user_id, cl.assigned_user_id"
                    + " FROM whatsapp_media w JOIN lead_messages m ON m.id = w.message_id"
                    + " JOIN stored_files s ON s.id = w.stored_file_id"
                    + "   AND s.dealership_id = w.dealership_id AND s.deleted_at IS NULL"
                    + " LEFT JOIN leads l ON l.id = m.lead_id"
                    + " LEFT JOIN whatsapp_conversations c ON c.id = m.conversation_id"
                    + " LEFT JOIN leads cl ON cl.id = c.lead_id"
                    + " WHERE w.message_id = ? AND w.dealership_id = ?",
                (rs, i) ->
                    new Found(
                        rs.getLong(1),
                        rs.getString(2),
                        rs.getString(3),
                        rs.getLong(4),
                        rs.getObject(5, Long.class),
                        rs.getObject(6, Long.class)),
                messageId,
                leads.currentDealershipId())
            .stream()
            .findFirst()
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND));
    Long scope = leads.visibilityScope();
    if (scope != null && !scope.equals(f.owner()) && !scope.equals(f.chatOwner())) {
      throw new DomainException(ErrorCode.NOT_FOUND);
    }
    Long actor = identity.currentUser().map(IdentityPort.CurrentUser::id).orElse(null);
    Instant since = clock.instant().minus(ONE_OPENING);
    if (audit.recentFor(AuditAction.WHATSAPP_FILE_OPENED, ENTITY, messageId).stream()
        .noneMatch(e -> Objects.equals(e.actorUserId(), actor) && e.occurredAt().isAfter(since))) {
      audit.record(AuditAction.WHATSAPP_FILE_OPENED, ENTITY, messageId);
    }
    return new Download(f.name(), f.mime(), f.size(), () -> storage.open(f.id()));
  }
}
