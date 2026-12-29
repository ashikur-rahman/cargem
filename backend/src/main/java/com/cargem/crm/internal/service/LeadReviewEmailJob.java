package com.cargem.crm.internal.service;

import com.cargem.identity.api.IdentityPort;
import com.cargem.identity.api.Permissions;
import com.cargem.platform.api.EmailPort;
import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * The email that goes with the 48-hour review (ADR-150, MD-07, user 28 Dec 10:33): each morning, to
 * the people who assign leads, how many leads passed 48 hours since the last morning and how many
 * wait in all. No customer, car or salesperson is named, and on a morning with nothing new nothing
 * is sent.
 *
 * <p>Off unless {@code CRM_REVIEW_EMAIL_ENABLED} is true, and it belongs on one server only: two
 * copies of the application would each send it.
 */
@Component
public class LeadReviewEmailJob {

  private static final Logger log = LoggerFactory.getLogger(LeadReviewEmailJob.class);

  private final JdbcTemplate jdbc;
  private final LeadReviewService reviews;
  private final IdentityPort identity;
  private final EmailPort email;
  private final Clock clock;
  private final boolean enabled;
  private final String baseUrl;

  public LeadReviewEmailJob(
      JdbcTemplate jdbc,
      LeadReviewService reviews,
      IdentityPort identity,
      EmailPort email,
      Clock clock,
      @Value("${cargem.crm.review-email.enabled:false}") boolean enabled,
      @Value("${cargem.app.base-url:http://localhost:8080}") String baseUrl) {
    this.jdbc = jdbc;
    this.reviews = reviews;
    this.identity = identity;
    this.email = email;
    this.clock = clock;
    this.enabled = enabled;
    this.baseUrl = baseUrl;
  }

  @Scheduled(cron = "${cargem.crm.review-email.cron:0 0 8 * * *}", zone = "Europe/London")
  public void scheduledRun() {
    if (enabled) {
      log.info("48-hour review email: {} sent", run());
    }
  }

  /** Sends this morning's emails, whatever the switch says; returns how many went out. */
  int run() {
    int sent = 0;
    for (long dealership :
        jdbc.queryForList("SELECT id FROM dealerships WHERE active ORDER BY id", Long.class)) {
      sent += send(dealership);
    }
    return sent;
  }

  private int send(long dealership) {
    Instant yesterday = clock.instant().minus(LeadReviewService.REVIEW_AFTER.plusDays(1));
    var due = reviews.dueIn(dealership);
    long fresh = due.stream().filter(d -> d.heldSince().isAfter(yesterday)).count();
    if (fresh == 0) {
      return 0;
    }
    String text =
        """
        %s passed 48 hours without a reservation or deposit since yesterday morning.
        %d in all are waiting for review.

        Review them on My day: %s/crm/my-day#review-title

        Nothing is reassigned automatically.
        """
            .formatted(fresh == 1 ? "1 lead has" : fresh + " leads have", due.size(), baseUrl);
    int sent = 0;
    for (var person : identity.staffWithPermission(dealership, Permissions.CRM_ASSIGN_LEAD)) {
      String to = identity.emailOf(person.id(), dealership).orElse(null);
      if (to == null) {
        continue;
      }
      try {
        email.sendNotice(to, "Leads waiting for review", text);
        sent++;
      } catch (RuntimeException ex) {
        // The id only: never an address (AGENTS §6.7).
        log.warn(
            "48-hour review email to user {} was not delivered ({})",
            person.id(),
            ex.getClass().getSimpleName());
      }
    }
    return sent;
  }
}
