package com.cargem.integration.internal.whatsapp;

import com.cargem.crm.api.WhatsAppInbox;
import com.cargem.integration.internal.domain.WhatsAppWebhookEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Handles what Meta sent, from the saved rows and oldest first (ADR-161). Each message is its own
 * transaction, and one already held is passed over, so a row can be tried again safely and one bad
 * message never keeps back the others. Logs ids and counts only, never a message or a phone number.
 */
@Component
public class WhatsAppEventProcessor {

  private static final Logger log = LoggerFactory.getLogger(WhatsAppEventProcessor.class);
  private static final int BATCH = 50;
  static final int TRIES = 8;

  /** How long Meta may take to tell of a message written on the phone after telling its status. */
  private static final Duration EARLY = Duration.ofSeconds(30);

  private record Event(long id, String body, int attempts) {}

  private final WhatsAppSettings settings;
  private final WhatsAppDealership dealership;
  private final WhatsAppInbox inbox;
  private final JdbcTemplate jdbc;
  private final ObjectMapper json;
  private final Clock clock;

  /** Whether what was saved before the server had this number was looked through. */
  private boolean caughtUp;

  public WhatsAppEventProcessor(
      WhatsAppSettings settings,
      WhatsAppDealership dealership,
      WhatsAppInbox inbox,
      JdbcTemplate jdbc,
      ObjectMapper json,
      Clock clock) {
    this.settings = settings;
    this.dealership = dealership;
    this.inbox = inbox;
    this.jdbc = jdbc;
    this.json = json;
    this.clock = clock;
  }

  @Scheduled(
      initialDelayString = "${cargem.integration.whatsapp.process-initial-delay:PT10S}",
      fixedDelayString = "${cargem.integration.whatsapp.process-interval:PT2S}")
  public void scheduledRun() {
    try {
      run();
    } catch (RuntimeException ex) {
      log.error("WhatsApp: handling what arrived failed: {}", ex.getClass().getName());
    }
  }

  /** Customers' files, apart from the messages, so that a long video holds none of them up. */
  @Scheduled(
      initialDelayString = "${cargem.integration.whatsapp.process-initial-delay:PT10S}",
      fixedDelayString = "${cargem.integration.whatsapp.process-interval:PT2S}")
  public void scheduledFiles() {
    try {
      fetchFiles();
    } catch (RuntimeException ex) {
      log.error("WhatsApp: fetching files failed: {}", ex.getClass().getName());
    }
  }

  /** Whoever Meta did not block, such as after 24 hours, is blocked there once they write again. */
  @Scheduled(
      initialDelayString = "${cargem.integration.whatsapp.block-initial-delay:PT1M}",
      fixedDelayString = "${cargem.integration.whatsapp.block-interval:PT5M}")
  public void scheduledBlocks() {
    try {
      blockWaiting();
    } catch (RuntimeException ex) {
      log.error("WhatsApp: blocking at Meta failed: {}", ex.getClass().getName());
    }
  }

  /** Returns how many people Meta now blocks. */
  public int blockWaiting() {
    if (!settings.configured()) {
      return 0;
    }
    return dealership.id().map(id -> dealership.as(id, inbox::blockWaiting)).orElse(0);
  }

  /** Fetches customers' files that wait; returns how many were kept. */
  public int fetchFiles() {
    if (!settings.configured()) {
      return 0;
    }
    return dealership.id().map(id -> dealership.as(id, inbox::fetchFiles)).orElse(0);
  }

  /** Handles what is waiting; returns how many calls were finished. */
  public synchronized int run() {
    if (!settings.configured()) {
      return 0;
    }
    Optional<Long> id = dealership.id();
    if (id.isEmpty()) {
      return 0;
    }
    return dealership.as(
        id.get(),
        () -> {
          catchUp(id.get());
          inbox.expireUnanswered();
          int done = 0;
          for (Event event : waiting(id.get())) {
            done += handle(event) ? 1 : 0;
          }
          return done;
        });
  }

  /**
   * Customers may write to a number before the server is told that it is Cargem's. Those calls were
   * kept as another number's, and are handled now. Settings change only with a restart, so once.
   */
  private void catchUp(long dealershipId) {
    if (caughtUp) {
      return;
    }
    int found =
        jdbc.update(
            "UPDATE whatsapp_webhook_events SET state = 'RECEIVED'"
                + " WHERE dealership_id = ? AND state = 'UNKNOWN_NUMBER' AND body ~ ?",
            dealershipId,
            "\"phone_number_id\"\\s*:\\s*\"" + settings.phoneNumberId() + "\"");
    caughtUp = true;
    if (found > 0) {
      log.info("WhatsApp: {} calls saved earlier are for the number set now", found);
    }
  }

  private List<Event> waiting(long dealershipId) {
    return jdbc.query(
        "SELECT id, body, attempts FROM whatsapp_webhook_events"
            + " WHERE dealership_id = ? AND state = 'RECEIVED'"
            + " AND (next_attempt_at IS NULL OR next_attempt_at <= ?)"
            + " ORDER BY received_at, id LIMIT "
            + BATCH,
        (rs, i) -> new Event(rs.getLong(1), rs.getString(2), rs.getInt(3)),
        dealershipId,
        Timestamp.from(clock.instant()));
  }

  private boolean handle(Event event) {
    WhatsAppEventReader.Contents contents;
    try {
      contents = WhatsAppEventReader.read(json.readTree(event.body()), settings.phoneNumberId());
    } catch (java.io.IOException ex) {
      finish(event, WhatsAppWebhookEvent.FAILED, "The saved call is not JSON");
      return false;
    }
    Placing customers = place(event, contents.messages(), inbox::receive);
    Placing ours = place(event, contents.written(), inbox::writtenOnPhone);
    String failure = customers.failure() == null ? ours.failure() : customers.failure();
    boolean early = false;
    for (WhatsAppInbox.Progress progress : contents.progress()) {
      try {
        early |= !inbox.progress(progress);
      } catch (RuntimeException ex) {
        failure = ex.getClass().getSimpleName();
        log.warn("WhatsApp: a status in call {} was not handled: {}", event.id(), failure);
      }
    }
    if (failure == null && early && event.attempts() == 0) {
      later(event, null, EARLY);
      return false;
    }
    if (failure == null) {
      finish(event, WhatsAppWebhookEvent.PROCESSED, null);
      if (!contents.messages().isEmpty() || !contents.written().isEmpty()) {
        log.info(
            "WhatsApp: call {} handled, {} messages, {} written on the phone, {} in WhatsApp"
                + " Intake",
            event.id(),
            contents.messages().size(),
            contents.written().size(),
            customers.waiting() + ours.waiting());
      }
      return true;
    }
    if (event.attempts() + 1 >= TRIES) {
      log.error("WhatsApp: call {} was given up after {} tries", event.id(), TRIES);
      finish(event, WhatsAppWebhookEvent.FAILED, failure);
    } else {
      // 5 seconds, then 10, 20 and so on, about ten minutes in all.
      later(event, failure, Duration.ofSeconds(5L << event.attempts()));
    }
    return false;
  }

  private void later(Event event, String error, Duration wait) {
    jdbc.update(
        "UPDATE whatsapp_webhook_events SET attempts = attempts + 1, last_error = ?,"
            + " next_attempt_at = ? WHERE id = ?",
        error,
        Timestamp.from(clock.instant().plus(wait)),
        event.id());
  }

  /** How many are in WhatsApp Intake, and why one was not handled. */
  private record Placing(int waiting, String failure) {}

  private Placing place(
      Event event,
      List<WhatsAppInbox.Incoming> messages,
      Function<WhatsAppInbox.Incoming, WhatsAppInbox.Placed> put) {
    int waiting = 0;
    String failure = null;
    for (WhatsAppInbox.Incoming message : messages) {
      try {
        if (put.apply(message) == WhatsAppInbox.Placed.WAITING) {
          waiting++;
        }
      } catch (RuntimeException ex) {
        failure = ex.getClass().getSimpleName();
        log.warn("WhatsApp: a message in call {} was not handled: {}", event.id(), failure);
      }
    }
    return new Placing(waiting, failure);
  }

  private void finish(Event event, String state, String error) {
    jdbc.update(
        "UPDATE whatsapp_webhook_events SET state = ?, attempts = attempts + 1, last_error = ?,"
            + " next_attempt_at = NULL, processed_at = ? WHERE id = ?",
        state,
        error,
        Timestamp.from(clock.instant()),
        event.id());
  }
}
