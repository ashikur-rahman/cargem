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
 * INT-R-50, approved by the user 2026-12-28 11:13: the messages emails left on leads before
 * boilerplate was removed are cleaned once, each through {@link
 * EmailIngestionService#cleanSavedText}. The stored originals are not changed, and a cleaned
 * message is not changed again however often this runs. Runs at start-up only while {@code
 * cargem.integration.lead-email-cleanup.enabled} is true ({@code LEAD_EMAIL_CLEANUP_ENABLED});
 * switch it off again afterwards. Each dealership's emails are cleaned inside that dealership.
 */
@Component
public class LeadEmailCleanup implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(LeadEmailCleanup.class);

  /** Emails read again, and lead messages cleaned now. */
  public record Result(int checked, int cleaned) {}

  /** The clean-up acting in one dealership: no user and no authority. */
  record CleanupPrincipal(long dealershipId) implements DealershipScoped {
    @Override
    public String toString() {
      return "lead email clean-up";
    }
  }

  private final JdbcTemplate jdbc;
  private final EmailIngestionService emails;
  private final boolean enabled;

  public LeadEmailCleanup(
      JdbcTemplate jdbc,
      EmailIngestionService emails,
      @Value("${cargem.integration.lead-email-cleanup.enabled:false}") boolean enabled) {
    this.jdbc = jdbc;
    this.emails = emails;
    this.enabled = enabled;
  }

  @Override
  public void run(ApplicationArguments args) {
    if (!enabled) {
      return;
    }
    Result result = clean();
    log.info(
        "Lead email clean-up: {} received emails read again, {} lead messages cleaned",
        result.checked(),
        result.cleaned());
  }

  /** Cleans every dealership's saved lead emails, oldest first. */
  public Result clean() {
    int checked = 0;
    int cleaned = 0;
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
              new CleanupPrincipal(dealershipId), null, List.of()));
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
            cleaned += emails.cleanSavedText(id);
          } catch (RuntimeException ex) {
            // Ids only: never the email or the customer (AGENTS §6.7).
            log.warn(
                "Lead email clean-up: email item {} not cleaned ({})",
                id,
                ex.getClass().getSimpleName());
          }
        }
      } finally {
        SecurityContextHolder.setContext(previous);
      }
    }
    return new Result(checked, cleaned);
  }
}
