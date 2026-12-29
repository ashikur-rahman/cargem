package com.cargem.crm.internal.service;

import com.cargem.crm.api.CrmDtos;
import com.cargem.crm.api.FinanceProgressPort;
import com.cargem.crm.internal.domain.Lead;
import com.cargem.identity.api.IdentityPort;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Whether an open lead is hot, warm or cold (ADR-149, MD-18, user 29 Dec 09:49): worked out from
 * what is recorded on it each time it is shown, so the board, the list and the lead agree and there
 * is no timer. A person's own mark wins for {@code mark-days}, then the rules decide again. Never
 * set from an AI or provider score (CRM-R-41), and it changes neither the stage nor the order.
 *
 * <p>The customer's last sign of life is their latest enquiry, message, visit, follow-up that was
 * finished without "did not answer", or recorded contact on a stage move. A reply sent to a
 * person's own mailbox is not seen here, so an email that got no reply never makes a lead cold.
 */
@Service
public class LeadTemperatureService {

  private static final ZoneId LONDON = ZoneId.of("Europe/London");
  private static final DateTimeFormatter DAY =
      DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK).withZone(LONDON);

  /** One lead's level and why; {@code info} is what the screens show. */
  record Reading(Lead.Temperature level, CrmDtos.TemperatureInfo info) {}

  private record Signals(
      String mark,
      Instant markedAt,
      Long markedBy,
      String markReason,
      Instant visitAt,
      String visitType,
      boolean booked,
      Instant arrivedAt,
      int enquiries,
      Instant lastSign,
      int unanswered) {}

  private final JdbcTemplate jdbc;
  private final FinanceProgressPort finance;
  private final IdentityPort identity;
  private final Clock clock;
  private final int markDays;
  private final int bookingDays;
  private final int visitDays;
  private final int enquiryDays;
  private final int enquiries;
  private final int silentDays;
  private final int unanswered;

  public LeadTemperatureService(
      JdbcTemplate jdbc,
      FinanceProgressPort finance,
      IdentityPort identity,
      Clock clock,
      @Value("${cargem.crm.temperature.mark-days:7}") int markDays,
      @Value("${cargem.crm.temperature.booking-days:7}") int bookingDays,
      @Value("${cargem.crm.temperature.visit-days:3}") int visitDays,
      @Value("${cargem.crm.temperature.enquiry-days:7}") int enquiryDays,
      @Value("${cargem.crm.temperature.enquiries:2}") int enquiries,
      @Value("${cargem.crm.temperature.silent-days:14}") int silentDays,
      @Value("${cargem.crm.temperature.unanswered:3}") int unanswered) {
    this.jdbc = jdbc;
    this.finance = finance;
    this.identity = identity;
    this.clock = clock;
    this.markDays = markDays;
    this.bookingDays = bookingDays;
    this.visitDays = visitDays;
    this.enquiryDays = enquiryDays;
    this.enquiries = enquiries;
    this.silentDays = silentDays;
    this.unanswered = unanswered;
  }

  /**
   * The open ones of these leads, read together; {@code reserved} holds the reservation marker of
   * each lead that is reserved now.
   */
  Map<Long, Reading> of(
      long dealership, Collection<Lead> leads, Map<Long, CrmDtos.ReservationItem> reserved) {
    List<Long> ids = leads.stream().filter(Lead::isOpen).map(Lead::getId).toList();
    Map<Long, Reading> out = new HashMap<>();
    if (ids.isEmpty()) {
      return out;
    }
    Instant now = clock.instant();
    Map<Long, Signals> signals = signals(dealership, ids, now);
    Map<Long, String> underWay = finance.underWay(dealership, ids);
    List<Long> markers =
        signals.values().stream()
            .map(Signals::markedBy)
            .filter(java.util.Objects::nonNull)
            .distinct()
            .toList();
    Map<Long, String> names =
        markers.isEmpty() ? Map.of() : identity.displayNames(markers, dealership);
    signals.forEach(
        (id, s) -> out.put(id, read(s, reserved.get(id), underWay.get(id), names, now)));
    return out;
  }

  private Reading read(
      Signals s,
      CrmDtos.ReservationItem reservation,
      String financeStatus,
      Map<Long, String> names,
      Instant now) {
    Instant until = s.markedAt() == null ? null : s.markedAt().plus(Duration.ofDays(markDays));
    if (until != null && until.isAfter(now)) {
      String by = s.markedBy() == null ? null : names.get(s.markedBy());
      return new Reading(
          Lead.Temperature.valueOf(s.mark()),
          new CrmDtos.TemperatureInfo(
              "Marked by " + (by == null ? "a former user" : by),
              true,
              s.markedAt(),
              until,
              s.markReason()));
    }
    String hot = whyHot(s, reservation, financeStatus, now);
    if (hot != null) {
      return automatic(Lead.Temperature.HOT, hot);
    }
    String cold = whyCold(s, now);
    return cold != null
        ? automatic(Lead.Temperature.COLD, cold)
        : automatic(Lead.Temperature.WARM, "Nothing that makes it hot or cold");
  }

  private String whyHot(
      Signals s, CrmDtos.ReservationItem reservation, String financeStatus, Instant now) {
    if (reservation != null) {
      return "Reservation or deposit paid";
    }
    if (s.visitAt() != null) {
      return s.visitType() + " on " + DAY.format(s.visitAt());
    }
    if (s.arrivedAt() != null && !s.arrivedAt().isBefore(now.minus(Duration.ofDays(visitDays)))) {
      return "Customer came in on " + DAY.format(s.arrivedAt());
    }
    if (financeStatus != null) {
      return "APPROVED".equals(financeStatus) ? "Finance approved" : "Finance in progress";
    }
    return s.enquiries() >= enquiries
        ? s.enquiries() + " enquiries in " + enquiryDays + " days"
        : null;
  }

  private String whyCold(Signals s, Instant now) {
    if (s.booked()) {
      return null;
    }
    if (s.unanswered() >= unanswered) {
      return s.unanswered() + " calls in a row not answered";
    }
    long silent = Duration.between(s.lastSign(), now).toDays();
    return silent >= silentDays ? "Nothing from the customer for " + silent + " days" : null;
  }

  private static Reading automatic(Lead.Temperature level, String why) {
    return new Reading(level, new CrmDtos.TemperatureInfo(why, false, null, null, null));
  }

  private Map<Long, Signals> signals(long dealership, List<Long> ids, Instant now) {
    Instant today = LocalDate.now(clock.withZone(LONDON)).atStartOfDay(LONDON).toInstant();
    Map<Long, Signals> out = new HashMap<>();
    jdbc.query(
        con -> {
          var ps =
              con.prepareStatement(
                  "SELECT d.*, (SELECT count(*) FROM crm_activities n WHERE n.lead_id = d.id"
                      + "   AND n.status = 'COMPLETED' AND n.no_answer"
                      + "   AND n.completed_at > d.last_sign) AS unanswered"
                      + " FROM (SELECT l.id, l.temperature, l.temperature_set_at,"
                      + "   l.temperature_set_by, l.temperature_reason,"
                      + "   v.due_at AS visit_at, v.label AS visit_type,"
                      + "   EXISTS (SELECT 1 FROM crm_activities b WHERE b.lead_id = l.id"
                      + "     AND b.status = 'OPEN' AND b.due_at >= ?) AS booked,"
                      + "   (SELECT max(a.arrived_at) FROM crm_activities a"
                      + "     WHERE a.lead_id = l.id) AS arrived_at,"
                      + "   (SELECT count(*) FROM lead_source_touches t"
                      + "     JOIN leads tl ON tl.id = t.lead_id AND tl.sandbox = l.sandbox"
                      + "     WHERE t.dealership_id = l.dealership_id"
                      + "     AND (t.lead_id = l.id OR t.customer_id = l.customer_id)"
                      + "     AND t.channel <> 'MIGRATED' AND t.touched_at >= ?) AS enquiries,"
                      + "   GREATEST(l.created_at,"
                      + "     (SELECT max(t.touched_at) FROM lead_source_touches t"
                      + "       WHERE t.lead_id = l.id),"
                      + "     (SELECT max(m.occurred_at) FROM lead_messages m"
                      + "       WHERE m.lead_id = l.id AND m.direction = 'INBOUND'),"
                      + "     (SELECT max(a.arrived_at) FROM crm_activities a"
                      + "       WHERE a.lead_id = l.id),"
                      + "     (SELECT max(a.completed_at) FROM crm_activities a"
                      + "       WHERE a.lead_id = l.id AND a.status = 'COMPLETED'"
                      + "       AND NOT a.no_answer),"
                      + "     (SELECT max(h.entered_at) FROM lead_stage_history h"
                      + "       WHERE h.lead_id = l.id AND h.contact_channels IS NOT NULL)"
                      + "   ) AS last_sign"
                      + "   FROM leads l LEFT JOIN LATERAL (SELECT a.due_at, t.label"
                      + "     FROM crm_activities a JOIN activity_types t ON t.id = a.type_id"
                      + "     WHERE a.lead_id = l.id AND a.status = 'OPEN' AND t.on_premises"
                      + "     AND a.due_at >= ? AND a.due_at < ?"
                      + "     ORDER BY a.due_at, a.id LIMIT 1) v ON true"
                      + "   WHERE l.dealership_id = ? AND l.id = ANY(?)) d");
          ps.setTimestamp(1, Timestamp.from(now));
          ps.setTimestamp(2, Timestamp.from(now.minus(Duration.ofDays(enquiryDays))));
          ps.setTimestamp(3, Timestamp.from(today));
          ps.setTimestamp(4, Timestamp.from(now.plus(Duration.ofDays(bookingDays))));
          ps.setLong(5, dealership);
          ps.setArray(6, con.createArrayOf("bigint", ids.toArray()));
          return ps;
        },
        rs -> {
          out.put(rs.getLong("id"), signals(rs));
        });
    return out;
  }

  private static Signals signals(ResultSet rs) throws SQLException {
    return new Signals(
        rs.getString("temperature"),
        instant(rs, "temperature_set_at"),
        rs.getObject("temperature_set_by", Long.class),
        rs.getString("temperature_reason"),
        instant(rs, "visit_at"),
        rs.getString("visit_type"),
        rs.getBoolean("booked"),
        instant(rs, "arrived_at"),
        rs.getInt("enquiries"),
        instant(rs, "last_sign"),
        rs.getInt("unanswered"));
  }

  private static Instant instant(ResultSet rs, String column) throws SQLException {
    Timestamp t = rs.getTimestamp(column);
    return t == null ? null : t.toInstant();
  }
}
