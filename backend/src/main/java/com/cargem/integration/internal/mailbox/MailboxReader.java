package com.cargem.integration.internal.mailbox;

import com.cargem.integration.internal.domain.IntegrationConnector;
import com.cargem.integration.internal.repo.IntegrationConnectorRepository;
import com.cargem.integration.internal.service.EmailIngestionService;
import com.cargem.platform.api.tenancy.DealershipScoped;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Reads new messages from {@code M365_EMAIL} every {@code M365_POLL_INTERVAL} (default 10 minutes)
 * and hands each one to the same ingestion path as a manual upload (ADR-102, INT-R-42).
 *
 * <ul>
 *   <li>A cursor (the received time of the last message handled) is kept on the connector, so each
 *       check asks Microsoft only for what is new. The first check goes back {@code M365_BACKFILL}.
 *   <li>A message the dealership already holds, by Message-ID, from either connector, is not
 *       downloaded again (INT-R-25).
 *   <li>Each message is its own transaction. If one cannot be stored the check stops there and the
 *       cursor stays before it, so the next check tries it again: nothing is lost (INT-R-32).
 *   <li>The reader acts for one dealership ({@code M365_DEALERSHIP_CODE}) through a connector
 *       principal, never as a user, and never reads any other mailbox (INT-R-19).
 * </ul>
 */
@Service
public class MailboxReader {

  public static final String CONNECTOR = "M365_SALES";
  static final String PROVIDER = "MICROSOFT_365";
  static final int MAX_MESSAGE_BYTES = 15 * 1024 * 1024;

  private static final Logger log = LoggerFactory.getLogger(MailboxReader.class);

  /** The connector acting for its dealership; holds no user, no authority and no secret. */
  record ConnectorPrincipal(long dealershipId) implements DealershipScoped {
    @Override
    public String toString() {
      return "connector " + CONNECTOR;
    }
  }

  /** What one check did. */
  public record CheckResult(
      boolean ran, int listed, int added, int skipped, int failed, String error) {}

  private final M365Settings settings;
  private final MailboxSource graph;
  private final EmailIngestionService ingestion;
  private final IntegrationConnectorRepository connectors;
  private final JdbcTemplate jdbc;
  private final TransactionTemplate tx;
  private final ObjectMapper json;
  private final Clock clock;
  private final AtomicBoolean running = new AtomicBoolean();

  public MailboxReader(
      M365Settings settings,
      GraphMailbox graph,
      EmailIngestionService ingestion,
      IntegrationConnectorRepository connectors,
      JdbcTemplate jdbc,
      TransactionTemplate tx,
      ObjectMapper json,
      Clock clock) {
    this.settings = settings;
    this.graph = graph;
    this.ingestion = ingestion;
    this.connectors = connectors;
    this.jdbc = jdbc;
    this.tx = tx;
    this.json = json;
    this.clock = clock;
  }

  @Scheduled(
      initialDelayString = "${cargem.integration.m365.initial-delay:PT1M}",
      fixedDelayString = "${cargem.integration.m365.poll-interval:PT10M}")
  public void scheduledCheck() {
    if (settings.configured()) {
      check();
    }
  }

  /** The dealership the mailbox belongs to, when it is configured and that dealership exists. */
  public Optional<Long> dealershipId() {
    if (!settings.configured()) {
      return Optional.empty();
    }
    List<Long> ids =
        jdbc.queryForList(
            "SELECT id FROM dealerships WHERE active AND code = ?",
            Long.class,
            settings.dealershipCode());
    return ids.size() == 1 ? Optional.of(ids.get(0)) : Optional.empty();
  }

  /** One check now, from the scheduler or from "Check now". */
  public CheckResult check() {
    return check(graph);
  }

  CheckResult check(MailboxSource source) {
    Optional<Long> dealership = dealershipId();
    if (dealership.isEmpty()) {
      log.warn(
          "Mailbox reader: not configured, or dealership {} not found", settings.dealershipCode());
      return new CheckResult(false, 0, 0, 0, 0, "The mailbox is not configured");
    }
    if (!running.compareAndSet(false, true)) {
      return new CheckResult(false, 0, 0, 0, 0, "A check is already running");
    }
    SecurityContext previous = SecurityContextHolder.getContext();
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(
        new UsernamePasswordAuthenticationToken(
            new ConnectorPrincipal(dealership.get()), null, List.of()));
    SecurityContextHolder.setContext(context);
    try {
      return run(source);
    } finally {
      SecurityContextHolder.setContext(previous);
      running.set(false);
    }
  }

  private CheckResult run(MailboxSource source) {
    Instant started = clock.instant();
    Instant cursor = tx.execute(s -> cursorOf(connector()));
    int listed = 0;
    int added = 0;
    int skipped = 0;
    int failed = 0;
    String error = null;
    try {
      List<MailboxSource.Summary> found = source.receivedSince(cursor, settings.maxPerCheck());
      listed = found.size();
      for (MailboxSource.Summary message : found) {
        String ref = message.internetMessageId();
        if (ref != null && ingestion.alreadyReceived(ref)) {
          skipped++;
          cursor = later(cursor, message.receivedAt());
          continue;
        }
        byte[] raw;
        try {
          raw = source.original(message.id(), MAX_MESSAGE_BYTES);
        } catch (MailboxSource.TooLarge tooLarge) {
          ingestion.recordTooLarge(
              CONNECTOR, PROVIDER, ref != null ? ref : "graph:" + message.id());
          failed++;
          cursor = later(cursor, message.receivedAt());
          continue;
        }
        try {
          ingestion.ingestFromMailbox(CONNECTOR, PROVIDER, raw);
          added++;
        } catch (RuntimeException ex) {
          // One message we cannot store or process must not block every later message (code review
          // finding 4): record it as failed so it stays visible, move past it, and carry on. Only
          // the exception class is logged, never the subject or sender (INT-R-39).
          log.error(
              "Mailbox reader: a message could not be processed ({}); recorded as failed",
              ex.getClass().getSimpleName());
          try {
            ingestion.recordUnprocessable(
                CONNECTOR, PROVIDER, ref != null ? ref : "graph:" + message.id(), raw);
          } catch (RuntimeException recordEx) {
            log.error(
                "Mailbox reader: a message could not even be recorded as failed ({})",
                recordEx.getClass().getSimpleName());
          }
          failed++;
        }
        cursor = later(cursor, message.receivedAt());
      }
    } catch (MailboxSource.MailboxException ex) {
      error = ex.getMessage();
    } catch (RuntimeException ex) {
      // A message that could not be stored: stop here, keep the cursor before it, try next time.
      log.error("Mailbox reader: a message could not be stored", ex);
      error = "A message could not be stored; it will be tried again at the next check";
    }
    Instant newCursor = cursor;
    String result = error;
    int l = listed;
    int a = added;
    int sk = skipped;
    int f = failed;
    tx.executeWithoutResult(
        s -> {
          IntegrationConnector connector = connector();
          connector.checked(
              result == null, result, config(connector, newCursor, l, a, sk, f, started), started);
          connectors.save(connector);
        });
    // Counts only: never a sender, subject or address (INT-R-39).
    log.info(
        "Mailbox reader: {} listed, {} added, {} already held, {} too large{}",
        listed,
        added,
        skipped,
        failed,
        error == null ? "" : "; stopped: " + error);
    return new CheckResult(true, listed, added, skipped, failed, error);
  }

  private IntegrationConnector connector() {
    return connectors
        .findByCode(CONNECTOR)
        .orElseGet(
            () ->
                connectors.save(
                    new IntegrationConnector(
                        CONNECTOR, PROVIDER, "EMAIL", "ACTIVE", clock.instant())));
  }

  /** Where the last check stopped; the first check, or a different mailbox, starts at backfill. */
  private Instant cursorOf(IntegrationConnector connector) {
    connector.describe("ACTIVE", "env:M365_CLIENT_SECRET", clock.instant());
    JsonNode config = read(connector.getConfig());
    if (settings.mailbox().equals(config.path("mailbox").asText())
        && settings.folder().equals(config.path("folder").asText())
        && config.hasNonNull("cursor")) {
      return Instant.parse(config.get("cursor").asText());
    }
    return clock.instant().atZone(ZoneOffset.UTC).minus(settings.backfill()).toInstant();
  }

  private String config(
      IntegrationConnector connector,
      Instant cursor,
      int listed,
      int added,
      int skipped,
      int failed,
      Instant at) {
    ObjectNode config = (ObjectNode) read(connector.getConfig());
    config.put("mailbox", settings.mailbox());
    config.put("folder", settings.folder());
    config.put("cursor", cursor.toString());
    ObjectNode last = config.putObject("lastCheck");
    last.put("at", at.toString());
    last.put("listed", listed);
    last.put("added", added);
    last.put("alreadyHeld", skipped);
    last.put("tooLarge", failed);
    return config.toString();
  }

  private JsonNode read(String config) {
    try {
      JsonNode node = json.readTree(config == null ? "{}" : config);
      return node.isObject() ? node : json.createObjectNode();
    } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
      return json.createObjectNode();
    }
  }

  private static Instant later(Instant a, Instant b) {
    return b.isAfter(a) ? b : a;
  }
}
