package com.cargem.chat.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.chat.api.ChatDtos;
import com.cargem.identity.api.IdentityPort;
import com.cargem.platform.api.FileStorage;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.io.InputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Files sent with chat messages (ADR-131). Content is checked, cleaned and kept by {@link
 * FileStorage} (JPEG, PNG and PDF by magic bytes; images re-encoded without EXIF or GPS); this
 * class decides how many, how large, who may open them, and records each opening.
 */
@Service
public class ChatAttachmentService {

  /** At most this many files on one message. */
  public static final int MAX_FILES = 5;

  /** Each file, as uploaded (after the browser's compression). */
  public static final long MAX_FILE_BYTES = 10L * 1024 * 1024;

  /** All files of one message together. */
  public static final long MAX_TOTAL_BYTES = 20L * 1024 * 1024;

  private static final String ENTITY = "CHAT_ATTACHMENT";

  private final JdbcTemplate jdbc;
  private final NamedParameterJdbcTemplate named;
  private final FileStorage storage;
  private final ChatAccess access;
  private final AuditPort audit;

  public ChatAttachmentService(
      JdbcTemplate jdbc, FileStorage storage, ChatAccess access, AuditPort audit) {
    this.jdbc = jdbc;
    this.named = new NamedParameterJdbcTemplate(jdbc);
    this.storage = storage;
    this.access = access;
    this.audit = audit;
  }

  /** One file as received, before it is checked. */
  public record Upload(byte[] content, String fileName, String declaredType) {}

  /** A file to send to the caller, with its name and type for the response headers. */
  public record Download(String fileName, String mimeType, long sizeBytes, InputStream content) {}

  /** Refuses a set of files before anything is written. */
  void check(List<Upload> files) {
    if (files.size() > MAX_FILES) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "Attach at most " + MAX_FILES + " files to one message.");
    }
    long total = 0;
    for (Upload f : files) {
      if (f.content() == null || f.content().length == 0) {
        throw new DomainException(ErrorCode.VALIDATION_FAILED, "One of the files is empty.");
      }
      if (f.content().length > MAX_FILE_BYTES) {
        throw new DomainException(ErrorCode.FILE_TOO_LARGE, "Each file can be at most 10 MB.");
      }
      total += f.content().length;
    }
    if (total > MAX_TOTAL_BYTES) {
      throw new DomainException(
          ErrorCode.FILE_TOO_LARGE, "The files of one message can be at most 20 MB together.");
    }
  }

  /** Stores the files of a new message, in the caller's transaction. */
  void store(
      long dealershipId, long conversationId, long messageId, long uploader, List<Upload> files) {
    int position = 1;
    for (Upload f : files) {
      FileStorage.Stored stored =
          storage.store(dealershipId, f.content(), f.fileName(), f.declaredType(), uploader);
      jdbc.update(
          "INSERT INTO chat_attachments (dealership_id, conversation_id, message_id, stored_file_id,"
              + " position, original_size_bytes) VALUES (?, ?, ?, ?, ?, ?)",
          dealershipId,
          conversationId,
          messageId,
          stored.id(),
          position++,
          (long) f.content().length);
    }
  }

  /** The attachments of these messages, in order, keyed by message id. */
  Map<Long, List<ChatDtos.Attachment>> forMessages(Collection<Long> messageIds) {
    Map<Long, List<ChatDtos.Attachment>> out = new HashMap<>();
    if (messageIds.isEmpty()) {
      return out;
    }
    named.query(
        """
        SELECT a.message_id, a.public_id, f.original_filename, f.mime_detected, f.size_bytes,
               a.original_size_bytes
        FROM chat_attachments a
        JOIN stored_files f ON f.id = a.stored_file_id AND f.dealership_id = a.dealership_id
        WHERE a.message_id IN (:ids)
        ORDER BY a.message_id, a.position
        """,
        new MapSqlParameterSource("ids", messageIds),
        rs -> {
          String mime = rs.getString(4);
          out.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>())
              .add(
                  new ChatDtos.Attachment(
                      rs.getObject(2, UUID.class),
                      rs.getString(3),
                      mime,
                      rs.getLong(5),
                      rs.getLong(6),
                      mime.startsWith("image/")));
        });
    return out;
  }

  private record Found(
      long attachmentId,
      long conversationId,
      long storedFileId,
      Instant sentAt,
      String fileName,
      String mime,
      long size) {}

  private Found find(UUID publicId, long dealershipId) {
    return jdbc
        .query(
            """
            SELECT a.id, a.conversation_id, a.stored_file_id, m.sent_at, f.original_filename,
                   f.mime_detected, f.size_bytes
            FROM chat_attachments a
            JOIN chat_messages m ON m.id = a.message_id
            JOIN stored_files f ON f.id = a.stored_file_id AND f.dealership_id = a.dealership_id
            WHERE a.public_id = ? AND a.dealership_id = ? AND f.deleted_at IS NULL
            """,
            (rs, i) ->
                new Found(
                    rs.getLong(1),
                    rs.getLong(2),
                    rs.getLong(3),
                    rs.getTimestamp(4).toInstant(),
                    rs.getString(5),
                    rs.getString(6),
                    rs.getLong(7)),
            publicId,
            dealershipId)
        .stream()
        .findFirst()
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND));
  }

  /**
   * EP-CHAT-016: a file of a message the caller may read (a current participant, or a former one
   * for what was sent before they left). Anything else is not found, so nothing is confirmed.
   */
  @Transactional
  public Download openAsParticipant(UUID publicId) {
    IdentityPort.CurrentUser me = access.me();
    Found f = find(publicId, me.dealershipId());
    ChatAccess.Membership mine =
        access
            .membership(f.conversationId(), me.id(), me.dealershipId())
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND));
    if (mine.leftAt() != null && f.sentAt().isAfter(mine.leftAt())) {
      throw new DomainException(ErrorCode.NOT_FOUND);
    }
    Map<String, Object> changes = new LinkedHashMap<>();
    changes.put("conversationId", f.conversationId());
    audit.record(AuditAction.CHAT_ATTACHMENT_OPENED, ENTITY, f.attachmentId(), null, null, changes);
    return download(f);
  }

  /** EP-CHAT-026: any file of the dealership's conversations, for chat.monitor; audited. */
  @Transactional
  public Download openAsMonitor(UUID publicId) {
    IdentityPort.CurrentUser me = access.me();
    Found f = find(publicId, me.dealershipId());
    Map<String, Object> changes = new LinkedHashMap<>();
    changes.put("view", "attachment");
    changes.put("attachmentId", f.attachmentId());
    audit.record(
        AuditAction.CHAT_CONVERSATION_MONITORED,
        "CHAT_CONVERSATION",
        f.conversationId(),
        null,
        null,
        changes);
    return download(f);
  }

  private Download download(Found f) {
    return new Download(f.fileName(), f.mime(), f.size(), storage.open(f.storedFileId()));
  }
}
