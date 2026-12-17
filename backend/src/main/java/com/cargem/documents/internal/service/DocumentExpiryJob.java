package com.cargem.documents.internal.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * DST-R-2: a document the customer has not completed by its link's expiry becomes {@code EXPIRED}.
 * Reads already treat it as expired; this job writes it down once a day so lists, filters and
 * reports agree with what the customer sees. It never touches a completed or cancelled document,
 * and runs dealership by dealership so every statement carries its tenant (ADR-045).
 */
@Component
public class DocumentExpiryJob {

  private static final Logger log = LoggerFactory.getLogger(DocumentExpiryJob.class);

  private final JdbcTemplate jdbc;
  private final Clock clock;

  public DocumentExpiryJob(JdbcTemplate jdbc, Clock clock) {
    this.jdbc = jdbc;
    this.clock = clock;
  }

  @Scheduled(cron = "${cargem.documents.expiry-cron:0 10 2 * * *}", zone = "Europe/London")
  public void scheduledRun() {
    int total = run();
    if (total > 0) {
      log.info("Document expiry: {} documents expired", total);
    }
  }

  /** Expires every overdue document; returns how many changed. */
  @Transactional
  public int run() {
    Instant now = clock.instant();
    List<Long> dealerships =
        jdbc.queryForList("SELECT id FROM dealerships ORDER BY id", Long.class);
    int total = 0;
    for (long d : dealerships) {
      total +=
          jdbc.update(
              "UPDATE generated_documents SET status = 'EXPIRED', version = version + 1,"
                  + " updated_at = ? WHERE dealership_id = ? AND status IN ('SENT', 'VIEWED')"
                  + " AND expires_at IS NOT NULL AND expires_at < ?",
              CustomerDocumentService.ts(now),
              d,
              CustomerDocumentService.ts(now));
    }
    return total;
  }
}
