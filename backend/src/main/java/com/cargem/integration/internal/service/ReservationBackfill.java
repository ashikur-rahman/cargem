package com.cargem.integration.internal.service;

import com.cargem.platform.api.tenancy.DealershipScoped;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * ADR-136, approved by the user 2026-12-21 14:07: reservation emails received before reservation
 * emails were read are applied once, each through {@link
 * EmailIngestionService#applyEarlierReservation} (the same path as a new email). Every received
 * email that became a lead is read again; only reservation emails record anything, and one email is
 * recorded once however often this runs. Runs at start-up only while {@code
 * cargem.integration.reservation-backfill.enabled} is true ({@code RESERVATION_BACKFILL_ENABLED});
 * switch it off again afterwards. Each dealership's emails are applied inside that dealership.
 */
@Component
public class ReservationBackfill implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(ReservationBackfill.class);

  /** Emails read again, and reservations recorded now. */
  public record Result(int checked, int recorded) {}

  /** The backfill acting in one dealership: no user and no authority. */
  record BackfillPrincipal(long dealershipId) implements DealershipScoped {
    @Override
    public String toString() {
      return "reservation backfill";
    }
  }

  private final JdbcTemplate jdbc;
  private final EmailIngestionService emails;
  private final boolean enabled;

  public ReservationBackfill(
      JdbcTemplate jdbc,
      EmailIngestionService emails,
      @Value("${cargem.integration.reservation-backfill.enabled:false}") boolean enabled) {
    this.jdbc = jdbc;
    this.emails = emails;
    this.enabled = enabled;
  }

  @Override
  public void run(ApplicationArguments args) {
    if (!enabled) {
      return;
    }
    Result result = backfill();
    log.info(
        "Reservation backfill: {} received emails read again, {} reservations recorded",
        result.checked(),
        result.recorded());
  }

  /** Applies every dealership's earlier reservation emails, oldest first. */
  public Result backfill() {
    int checked = 0;
    int recorded = 0;
    List<Long> dealerships =
        jdbc.queryForList(
            "SELECT DISTINCT dealership_id FROM integration_ingestion WHERE channel = 'EMAIL'"
                + " AND state = 'IMPORTED' AND lead_id IS NOT NULL ORDER BY dealership_id",
            Long.class);
    for (long dealershipId : dealerships) {
      SecurityContext previous = SecurityContextHolder.getContext();
      SecurityContext context = SecurityContextHolder.createEmptyContext();
      context.setAuthentication(
          new UsernamePasswordAuthenticationToken(
              new BackfillPrincipal(dealershipId), null, List.of()));
      SecurityContextHolder.setContext(context);
      try {
        List<Long> items =
            jdbc.queryForList(
                "SELECT id FROM integration_ingestion WHERE dealership_id = ? AND channel = 'EMAIL'"
                    + " AND state = 'IMPORTED' AND lead_id IS NOT NULL ORDER BY received_at, id",
                Long.class,
                dealershipId);
        for (long id : items) {
          checked++;
          try {
            if (emails.applyEarlierReservation(id)) {
              recorded++;
            }
          } catch (RuntimeException ex) {
            // Ids only: never the email or the customer (AGENTS §6.7).
            log.warn(
                "Reservation backfill: email item {} not applied ({})",
                id,
                ex.getClass().getSimpleName());
          }
        }
      } finally {
        SecurityContextHolder.setContext(previous);
      }
    }
    return new Result(checked, recorded);
  }
}
