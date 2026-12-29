package com.cargem.integration.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.platform.api.tenancy.DealershipScoped;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Clears the Review emails tab of what nobody dealt with (ADR-150, MD-19, user 29 Dec 09:49): an
 * email still waiting {@code after-days} after it arrived is marked deleted, as a person's Delete
 * does, and says that the system did it. The stored original stays, and it can still be found under
 * Deleted and made into a lead. Finance emails and emails that could not be read are left alone.
 */
@Component
public class ReviewEmailClearing {

  private static final Logger log = LoggerFactory.getLogger(ReviewEmailClearing.class);

  /** The clearing acting in one dealership: no user and no authority. */
  record ClearingPrincipal(long dealershipId) implements DealershipScoped {
    @Override
    public String toString() {
      return "review email clearing";
    }
  }

  private final JdbcTemplate jdbc;
  private final TransactionTemplate tx;
  private final AuditPort audit;
  private final Clock clock;
  private final int afterDays;

  public ReviewEmailClearing(
      JdbcTemplate jdbc,
      TransactionTemplate tx,
      AuditPort audit,
      Clock clock,
      @Value("${cargem.integration.review-clearing.after-days:7}") int afterDays) {
    this.jdbc = jdbc;
    this.tx = tx;
    this.audit = audit;
    this.clock = clock;
    this.afterDays = afterDays;
  }

  /** Every hour, so a computer that is off at night still does it. */
  @Scheduled(
      initialDelayString = "${cargem.integration.review-clearing.initial-delay:PT10M}",
      fixedDelayString = "${cargem.integration.review-clearing.interval:PT1H}")
  public void scheduledRun() {
    int cleared = run();
    if (cleared > 0) {
      log.info("Review emails: {} cleared after {} days", cleared, afterDays);
    }
  }

  /** Clears every dealership's; returns how many. Nothing when {@code after-days} is 0. */
  public int run() {
    if (afterDays <= 0) {
      return 0;
    }
    int cleared = 0;
    for (long d : jdbc.queryForList("SELECT id FROM dealerships ORDER BY id", Long.class)) {
      SecurityContext previous = SecurityContextHolder.getContext();
      SecurityContext context = SecurityContextHolder.createEmptyContext();
      context.setAuthentication(
          new UsernamePasswordAuthenticationToken(new ClearingPrincipal(d), null, List.of()));
      SecurityContextHolder.setContext(context);
      try {
        Integer n = tx.execute(s -> clear(d));
        cleared += n == null ? 0 : n;
      } catch (RuntimeException ex) {
        log.error("Review emails of dealership {} were not cleared", d, ex);
      } finally {
        SecurityContextHolder.setContext(previous);
      }
    }
    return cleared;
  }

  private int clear(long dealership) {
    Instant now = clock.instant();
    int n =
        jdbc.update(
            "UPDATE integration_ingestion SET state = 'IGNORED', system_cleared_at = ?"
                + " WHERE dealership_id = ? AND channel = 'EMAIL' AND state = 'NEEDS_REVIEW'"
                + " AND NOT is_finance AND received_at < ?",
            Timestamp.from(now),
            dealership,
            Timestamp.from(now.minus(Duration.ofDays(afterDays))));
    if (n > 0) {
      // A count only: never a sender, subject or address (AGENTS §6.5).
      audit.record(
          AuditAction.EMAIL_ITEM_DISMISSED,
          "EMAIL_INGESTION",
          null,
          null,
          "cleared by the system",
          Map.of("cleared", n, "afterDays", afterDays));
    }
    return n;
  }
}
