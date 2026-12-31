package com.cargem.integration.internal.mailbox;

import com.cargem.integration.internal.domain.IntegrationConnector;
import com.cargem.integration.internal.repo.IntegrationConnectorRepository;
import com.cargem.integration.internal.service.EmailIngestionService;
import com.cargem.platform.api.tenancy.DealershipScoped;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.NestedExceptionUtils;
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
 *   <li>Each message is its own transaction. One that cannot be fetched or stored waits on a list
 *       kept with the cursor and is tried again at the next checks, while later messages go on:
 *       nothing is lost, and no message holds up another (INT-R-32, INT-R-53, ADR-168).
 *   <li>The reader acts for one dealership ({@code M365_DEALERSHIP_CODE}) through a connector
 *       principal, never as a user, and never reads any other mailbox (INT-R-19).
 * </ul>
 */
@Service
public class MailboxReader {

  public static final String CONNECTOR = "M365_SALES";
  static final String PROVIDER = "MICROSOFT_365";
  static final int MAX_MESSAGE_BYTES = 15 * 1024 * 1024;

  /** How often a message is tried, once a check, before it is put aside for a person. */
  static final int MAX_TRIES = 3;

  /** After so many failures in a row the fault is not in the messages: the check stops. */
  static final int MAX_FAILURES_IN_A_ROW = 3;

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
      boolean ran,
      int listed,
      int added,
      int skipped,
      int tooLarge,
      int putAside,
      int waiting,
      String error) {
    static CheckResult notRun(String why) {
      return new CheckResult(false, 0, 0, 0, 0, 0, 0, why);
    }
  }

  /** A message to store: Microsoft's id, its Message-ID, and the tries that failed so far. */
  private record Message(String id, String ref, int tries) {}

  /** One check as it goes: how far it is, what waits for a later check, and the counts. */
  private static final class Progress {
    Instant cursor;
    final List<Message> waiting = new ArrayList<>();
    final List<Message> failedNow = new ArrayList<>();
    int failuresInARow;
    int listed;
    int added;
    int skipped;
    int tooLarge;
    int putAside;
    String error;

    boolean stop() {
      return failuresInARow >= MAX_FAILURES_IN_A_ROW;
    }
  }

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
      return CheckResult.notRun("The mailbox is not configured");
    }
    if (!running.compareAndSet(false, true)) {
      return CheckResult.notRun("A check is already running");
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
    Progress check = tx.execute(s -> resume(connector()));
    try {
      List<Message> earlier = List.copyOf(check.waiting);
      List<MailboxSource.Summary> found =
          source.receivedSince(check.cursor, settings.maxPerCheck());
      check.listed = found.size();
      for (MailboxSource.Summary summary : found) {
        String messageId = summary.internetMessageId();
        String ref = messageId != null ? messageId : "graph:" + summary.id();
        if (earlier.stream().noneMatch(m -> m.ref().equals(ref))) {
          take(source, check, new Message(summary.id(), ref, 0));
        }
        check.cursor = later(check.cursor, summary.receivedAt());
        if (check.stop()) {
          break;
        }
      }
      // After the new ones, so that a message that always fails never keeps them waiting.
      for (Message message : earlier) {
        if (check.stop()) {
          break;
        }
        take(source, check, message);
      }
    } catch (MailboxSource.MailboxException ex) {
      check.error = ex.getMessage();
    } catch (RuntimeException ex) {
      // Neither stored nor recorded: the cursor is still before it, so the next check finds it.
      log.error("Mailbox reader: the check stopped ({})", why(ex));
      check.error = "Emails could not be stored; they will be tried again at the next check";
    }
    if (check.error == null && !check.waiting.isEmpty()) {
      check.error =
          check.waiting.size()
              + (check.waiting.size() == 1 ? " email" : " emails")
              + " could not be stored yet; Cargem tries again at each check";
    }
    tx.executeWithoutResult(
        s -> {
          IntegrationConnector connector = connector();
          connector.checked(
              check.error == null, check.error, config(connector, check, started), started);
          connectors.save(connector);
        });
    // Counts only: never a sender, subject or address (INT-R-39).
    log.info(
        "Mailbox reader: {} listed, {} added, {} already held, {} too large, {} put aside,"
            + " {} waiting{}",
        check.listed,
        check.added,
        check.skipped,
        check.tooLarge,
        check.putAside,
        check.waiting.size(),
        check.error == null ? "" : "; " + check.error);
    return new CheckResult(
        true,
        check.listed,
        check.added,
        check.skipped,
        check.tooLarge,
        check.putAside,
        check.waiting.size(),
        check.error);
  }

  /**
   * Stores one message. One that cannot be fetched or stored stays on the waiting list; after
   * {@link #MAX_TRIES} it is recorded as FAILED, where staff see it, and leaves the list. Only
   * trouble with the mailbox itself, or a record that cannot be saved either, ends the check.
   */
  private void take(MailboxSource source, Progress check, Message message) {
    if (ingestion.alreadyReceived(message.ref())) {
      check.waiting.remove(message);
      check.skipped++;
      return;
    }
    byte[] raw = null;
    try {
      raw = source.original(message.id(), MAX_MESSAGE_BYTES);
      ingestion.ingestFromMailbox(CONNECTOR, PROVIDER, raw);
      check.added++;
    } catch (MailboxSource.MailboxException ex) {
      throw ex;
    } catch (MailboxSource.TooLarge ex) {
      ingestion.recordTooLarge(CONNECTOR, PROVIDER, message.ref());
      check.tooLarge++;
    } catch (RuntimeException | StackOverflowError ex) {
      log.error("Mailbox reader: a message could not be stored ({})", why(ex));
      if (message.tries() + 1 < MAX_TRIES) {
        check.failuresInARow++;
        check.failedNow.add(message);
        if (!check.waiting.contains(message)) {
          check.waiting.add(message);
        }
        return;
      }
      putAside(message.ref(), raw);
      check.putAside++;
    }
    check.failuresInARow = 0;
    check.waiting.remove(message);
  }

  /** What failed, never the exception's own words: they may quote the email (INT-R-39). */
  private static String why(Throwable ex) {
    Throwable root = NestedExceptionUtils.getMostSpecificCause(ex);
    return ex.getClass().getSimpleName()
        + ", "
        + (root instanceof SQLException sql
            ? "SQL state " + sql.getSQLState()
            : root.getClass().getSimpleName());
  }

  /** Records the message as FAILED: with its original or, when that is the trouble, without. */
  private void putAside(String ref, byte[] raw) {
    try {
      ingestion.recordUnprocessable(CONNECTOR, PROVIDER, ref, raw);
    } catch (RuntimeException ex) {
      ingestion.recordUnprocessable(CONNECTOR, PROVIDER, ref, null);
    }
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
  private Progress resume(IntegrationConnector connector) {
    connector.describe("ACTIVE", "env:M365_CLIENT_SECRET", clock.instant());
    JsonNode config = read(connector.getConfig());
    Progress check = new Progress();
    if (settings.mailbox().equals(config.path("mailbox").asText())
        && settings.folder().equals(config.path("folder").asText())
        && config.hasNonNull("cursor")) {
      check.cursor = Instant.parse(config.get("cursor").asText());
      for (JsonNode m : config.path("waiting")) {
        check.waiting.add(
            new Message(m.path("id").asText(), m.path("ref").asText(), m.path("tries").asInt()));
      }
    } else {
      check.cursor = clock.instant().atZone(ZoneOffset.UTC).minus(settings.backfill()).toInstant();
    }
    return check;
  }

  private String config(IntegrationConnector connector, Progress check, Instant at) {
    ObjectNode config = (ObjectNode) read(connector.getConfig());
    config.put("mailbox", settings.mailbox());
    config.put("folder", settings.folder());
    config.put("cursor", check.cursor.toString());
    ArrayNode waiting = config.putArray("waiting");
    for (Message m : check.waiting) {
      // A try counts against a message only when the same check stored another one; otherwise the
      // database or Microsoft may be the trouble, and the message simply waits.
      boolean counts = check.added > 0 && check.failedNow.contains(m);
      waiting
          .addObject()
          .put("id", m.id())
          .put("ref", m.ref())
          .put("tries", m.tries() + (counts ? 1 : 0));
    }
    ObjectNode last = config.putObject("lastCheck");
    last.put("at", at.toString());
    last.put("listed", check.listed);
    last.put("added", check.added);
    last.put("alreadyHeld", check.skipped);
    last.put("tooLarge", check.tooLarge);
    last.put("putAside", check.putAside);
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
