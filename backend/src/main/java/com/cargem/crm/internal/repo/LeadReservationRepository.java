package com.cargem.crm.internal.repo;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/**
 * What was paid to reserve a car: reservations that lead emails reported (ADR-136), one row per
 * email, and payments typed in when a person moves a lead into Reserved / Deposit (ADR-145), with
 * every correction of a typed one (ADR-146). A payment <em>counts</em> unless it was removed or is
 * another email's report of a payment already here (ADR-162); only the lead's own list of deposits
 * shows the others. A lead counts as <em>reserved</em> while it is not lost and stands at Reserved
 * / Deposit or a later stage (Handover, Won); a dealership without that stage counts every lead
 * that is not lost. Every query names the dealership (ADR-045).
 */
@Repository
public class LeadReservationRepository {

  /**
   * A lead's latest payment; {@code method} is null when an email reported it. {@code total} is
   * everything paid on the lead, in {@code payments} payments (ADR-159).
   */
  public record Row(
      long leadId,
      String vrm,
      BigDecimal amount,
      Instant reservedAt,
      String method,
      BigDecimal total,
      int payments) {}

  /**
   * A reservation on another open, reserved lead for one of {@code forLeadId}'s registrations;
   * {@code amount} is all that lead has paid on this registration (ADR-159).
   */
  public record Elsewhere(
      long forLeadId,
      String vrm,
      BigDecimal amount,
      Instant reservedAt,
      long reservingLeadId,
      UUID reservingPublicId,
      Long reservingAssignedUserId) {}

  /**
   * A payment on a lead as it stands now (ADR-146): {@code method} is null when an email reported
   * it, and {@code recordedBy} is who typed it. {@code sameAs} is the payment this email reported
   * again, and {@code removal} is there when a manager took it off the lead (ADR-162).
   */
  public record Payment(
      long id,
      long leadId,
      String vrm,
      BigDecimal amount,
      Instant reservedAt,
      String method,
      Long recordedBy,
      long version,
      Long sameAs,
      Removal removal) {

    /** Part of what was paid on the lead. */
    public boolean counts() {
      return sameAs == null && removal == null;
    }

    /** The same amount for the same car; a payment that names no car may be for any. */
    public boolean isFor(BigDecimal paid, String forVrm) {
      return amount.compareTo(paid) == 0 && (vrm == null || forVrm == null || vrm.equals(forVrm));
    }
  }

  /** Who removed a payment from its lead, when and why (ADR-162). */
  public record Removal(Long removedBy, Instant at, String reason) {}

  /** One correction of a typed payment (ADR-146): who, when, why, and the figures on both sides. */
  public record Correction(
      long paymentId,
      Long correctedBy,
      Instant at,
      String reason,
      BigDecimal oldAmount,
      String oldMethod,
      BigDecimal newAmount,
      String newMethod) {}

  /** Another open lead on a registration, and whether it is reserved itself. */
  public record OpenLead(
      long leadId, UUID publicId, Long assignedUserId, boolean reserved, Instant createdAt) {}

  /** True when the payment aliased {@code r} counts: see the class note. */
  private static final String COUNTS = " r.same_as_id IS NULL AND r.removed_at IS NULL";

  /** True when the stage aliased {@code s} is Reserved / Deposit or later. */
  private static final String RESERVED_STAGE =
      " NOT EXISTS (SELECT 1 FROM pipeline_stages rs WHERE rs.dealership_id = s.dealership_id"
          + " AND rs.board = 'LEAD' AND rs.code = 'RESERVED_DEPOSIT' AND rs.position > s.position)";

  private final JdbcTemplate jdbc;

  public LeadReservationRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /**
   * Holds the lead until the transaction ends, so two payments that arrive together are recorded
   * one after the other and the second sees the first.
   */
  public void hold(long dealershipId, long leadId) {
    jdbc.query(
        "SELECT id FROM leads WHERE dealership_id = ? AND id = ? FOR UPDATE",
        rs -> {},
        dealershipId,
        leadId);
  }

  /**
   * Records an email's reservation, with the payment it is about when that is on the lead already
   * ({@code sameAs}); false when that email's reservation is already recorded.
   */
  public boolean add(
      long dealershipId,
      long leadId,
      String vrm,
      BigDecimal amount,
      Instant reservedAt,
      Long ingestionId,
      Long sameAs,
      Instant at) {
    return jdbc.update(
            "INSERT INTO lead_reservations (dealership_id, lead_id, vrm, amount, reserved_at,"
                + " ingestion_id, same_as_id, recorded_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)"
                + " ON CONFLICT (ingestion_id) DO NOTHING",
            dealershipId,
            leadId,
            vrm,
            amount,
            Timestamp.from(reservedAt),
            ingestionId,
            sameAs,
            Timestamp.from(at))
        > 0;
  }

  /** Records a payment a person typed in, and who did (ADR-145). */
  public void addTyped(
      long dealershipId,
      long leadId,
      String vrm,
      BigDecimal amount,
      String method,
      long recordedBy,
      Instant at) {
    jdbc.update(
        "INSERT INTO lead_reservations (dealership_id, lead_id, vrm, amount, reserved_at, method,"
            + " recorded_by, recorded_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
        dealershipId,
        leadId,
        vrm,
        amount,
        Timestamp.from(at),
        method,
        recordedBy,
        Timestamp.from(at));
  }

  /**
   * Every payment on these leads, whatever their stage, latest first (ADR-146), with those that do
   * not count.
   */
  public List<Payment> paymentsOf(long dealershipId, Collection<Long> leadIds) {
    return ofLeads(
        "SELECT id, lead_id, vrm, amount, reserved_at, method, recorded_by, version, same_as_id,"
            + " removed_at, removed_by, removed_reason"
            + " FROM lead_reservations WHERE dealership_id = ? AND lead_id = ANY(?)"
            + " ORDER BY reserved_at DESC, id DESC",
        dealershipId,
        leadIds,
        (rs, i) -> {
          Timestamp removed = rs.getTimestamp("removed_at");
          return new Payment(
              rs.getLong("id"),
              rs.getLong("lead_id"),
              rs.getString("vrm"),
              rs.getBigDecimal("amount"),
              rs.getTimestamp("reserved_at").toInstant(),
              rs.getString("method"),
              rs.getObject("recorded_by", Long.class),
              rs.getLong("version"),
              rs.getObject("same_as_id", Long.class),
              removed == null
                  ? null
                  : new Removal(
                      rs.getObject("removed_by", Long.class),
                      removed.toInstant(),
                      rs.getString("removed_reason")));
        });
  }

  /** Every correction of these leads' payments, latest first (ADR-146). */
  public List<Correction> correctionsOf(long dealershipId, Collection<Long> leadIds) {
    return ofLeads(
        "SELECT e.reservation_id, e.edited_by, e.edited_at, e.reason, e.old_amount, e.old_method,"
            + " e.new_amount, e.new_method FROM lead_reservation_edits e"
            + " JOIN lead_reservations r ON r.id = e.reservation_id"
            + " AND r.dealership_id = e.dealership_id"
            + " WHERE e.dealership_id = ? AND r.lead_id = ANY(?)"
            + " ORDER BY e.edited_at DESC, e.id DESC",
        dealershipId,
        leadIds,
        (rs, i) ->
            new Correction(
                rs.getLong("reservation_id"),
                rs.getObject("edited_by", Long.class),
                rs.getTimestamp("edited_at").toInstant(),
                rs.getString("reason"),
                rs.getBigDecimal("old_amount"),
                rs.getString("old_method"),
                rs.getBigDecimal("new_amount"),
                rs.getString("new_method")));
  }

  private <T> List<T> ofLeads(
      String sql, long dealershipId, Collection<Long> leadIds, RowMapper<T> mapper) {
    if (leadIds.isEmpty()) {
      return List.of();
    }
    return jdbc.query(
        con -> {
          var ps = con.prepareStatement(sql);
          ps.setLong(1, dealershipId);
          ps.setArray(2, con.createArrayOf("bigint", leadIds.toArray()));
          return ps;
        },
        mapper);
  }

  /**
   * Puts the corrected figures on a typed payment and keeps the ones it had, with who, when and why
   * (ADR-146). False, with nothing changed, when it was corrected since {@code before} was read. A
   * payment an email reported is never changed.
   */
  public boolean correct(
      long dealershipId,
      Payment before,
      BigDecimal amount,
      String method,
      String reason,
      long correctedBy,
      Instant at) {
    int changed =
        jdbc.update(
            "UPDATE lead_reservations SET amount = ?, method = ?, version = version + 1"
                + " WHERE dealership_id = ? AND id = ? AND version = ? AND method IS NOT NULL"
                + " AND removed_at IS NULL",
            amount,
            method,
            dealershipId,
            before.id(),
            before.version());
    if (changed == 0) {
      return false;
    }
    jdbc.update(
        "INSERT INTO lead_reservation_edits (dealership_id, reservation_id, edited_by, edited_at,"
            + " reason, old_amount, new_amount, old_method, new_method)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
        dealershipId,
        before.id(),
        correctedBy,
        Timestamp.from(at),
        reason,
        before.amount(),
        amount,
        before.method(),
        method);
    return true;
  }

  /**
   * After a correction (ADR-162): the reservation emails that were about this payment stay so only
   * while the amount is still the same, and an email that reported the corrected amount for this
   * car after the payment was typed turns out to be about it.
   */
  public void matchEmails(long dealershipId, long leadId, Payment corrected, BigDecimal amount) {
    jdbc.update(
        "UPDATE lead_reservations SET same_as_id = NULL"
            + " WHERE dealership_id = ? AND same_as_id = ? AND amount <> ?",
        dealershipId,
        corrected.id(),
        amount);
    jdbc.update(
        "UPDATE lead_reservations SET same_as_id = ?"
            + " WHERE dealership_id = ? AND lead_id = ? AND id > ? AND method IS NULL"
            + " AND same_as_id IS NULL AND removed_at IS NULL AND amount = ?"
            + " AND (vrm IS NULL OR vrm = COALESCE(?, vrm))",
        corrected.id(),
        dealershipId,
        leadId,
        corrected.id(),
        amount,
        corrected.vrm());
  }

  /**
   * Takes a payment off its lead, with who, when and why (ADR-162); its row stays. False, with
   * nothing changed, when it was corrected or removed since {@code before} was read.
   */
  public boolean remove(
      long dealershipId, Payment before, String reason, long removedBy, Instant at) {
    return jdbc.update(
            "UPDATE lead_reservations SET removed_at = ?, removed_by = ?, removed_reason = ?,"
                + " version = version + 1"
                + " WHERE dealership_id = ? AND id = ? AND version = ? AND removed_at IS NULL"
                + " AND same_as_id IS NULL",
            Timestamp.from(at),
            removedBy,
            reason,
            dealershipId,
            before.id(),
            before.version())
        > 0;
  }

  /** The latest payment that counts on this lead, whatever stage it is in. */
  public Optional<Row> latestOf(long dealershipId, long leadId) {
    return jdbc
        .query(
            "SELECT r.lead_id, r.vrm, r.amount, r.reserved_at, r.method,"
                + " sum(r.amount) OVER () AS total, count(*) OVER () AS payments"
                + " FROM lead_reservations r WHERE r.dealership_id = ? AND r.lead_id = ? AND"
                + COUNTS
                + " ORDER BY r.reserved_at DESC, r.id DESC LIMIT 1",
            (rs, i) -> row(rs),
            dealershipId,
            leadId)
        .stream()
        .findFirst();
  }

  private static Row row(ResultSet rs) throws SQLException {
    return new Row(
        rs.getLong("lead_id"),
        rs.getString("vrm"),
        rs.getBigDecimal("amount"),
        rs.getTimestamp("reserved_at").toInstant(),
        rs.getString("method"),
        rs.getBigDecimal("total"),
        rs.getInt("payments"));
  }

  /** The latest reservation of each of these leads that is reserved now (see the class note). */
  public Map<Long, Row> reservedOf(long dealershipId, Collection<Long> leadIds) {
    Map<Long, Row> out = new HashMap<>();
    if (leadIds.isEmpty()) {
      return out;
    }
    jdbc.query(
        con -> {
          var ps =
              con.prepareStatement(
                  "SELECT DISTINCT ON (r.lead_id) r.lead_id, r.vrm, r.amount, r.reserved_at,"
                      + " r.method, sum(r.amount) OVER (PARTITION BY r.lead_id) AS total,"
                      + " count(*) OVER (PARTITION BY r.lead_id) AS payments"
                      + " FROM lead_reservations r"
                      + " JOIN leads l ON l.id = r.lead_id AND l.dealership_id = r.dealership_id"
                      + " JOIN pipeline_stages s ON s.id = l.stage_id"
                      + " WHERE r.dealership_id = ? AND r.lead_id = ANY(?) AND l.lost_at IS NULL"
                      + " AND"
                      + COUNTS
                      + " AND"
                      + RESERVED_STAGE
                      + " ORDER BY r.lead_id, r.reserved_at DESC, r.id DESC");
          ps.setLong(1, dealershipId);
          ps.setArray(2, con.createArrayOf("bigint", leadIds.toArray()));
          return ps;
        },
        rs -> {
          Row r = row(rs);
          out.put(r.leadId(), r);
        });
    return out;
  }

  /**
   * The open leads other than {@code leadId} on this registration (their primary one or any in
   * {@code lead_registrations}), newest first, at most 20; leads hidden from the board are left
   * out.
   */
  public List<OpenLead> openOn(long dealershipId, long leadId, String vrm, boolean sandbox) {
    return jdbc.query(
        "SELECT l.id, l.public_id, l.assigned_user_id, l.created_at,"
            + " (EXISTS (SELECT 1 FROM lead_reservations r WHERE r.dealership_id = l.dealership_id"
            + " AND r.lead_id = l.id AND"
            + COUNTS
            + ") AND"
            + RESERVED_STAGE
            + ") AS reserved"
            + " FROM leads l JOIN pipeline_stages s ON s.id = l.stage_id"
            + " WHERE l.dealership_id = ? AND l.id <> ? AND l.sandbox = ?"
            + " AND l.won_at IS NULL AND l.lost_at IS NULL AND l.board_hidden_at IS NULL"
            + " AND (l.vehicle_vrm = ? OR EXISTS (SELECT 1 FROM lead_registrations g"
            + " WHERE g.dealership_id = l.dealership_id AND g.lead_id = l.id AND g.vrm = ?))"
            + " ORDER BY l.created_at DESC, l.id DESC LIMIT 20",
        (rs, i) ->
            new OpenLead(
                rs.getLong("id"),
                rs.getObject("public_id", UUID.class),
                rs.getObject("assigned_user_id", Long.class),
                rs.getBoolean("reserved"),
                rs.getTimestamp("created_at").toInstant()),
        dealershipId,
        leadId,
        sandbox,
        vrm,
        vrm);
  }

  /**
   * For each of these open leads, the reservations on <em>other</em> open, reserved leads for one
   * of its registrations (its primary one or any in {@code lead_registrations}), latest first.
   */
  public List<Elsewhere> elsewhereOf(long dealershipId, Collection<Long> leadIds) {
    List<Elsewhere> out = new ArrayList<>();
    if (leadIds.isEmpty()) {
      return out;
    }
    jdbc.query(
        con -> {
          var ps =
              con.prepareStatement(
                  "SELECT l.id AS for_lead, r.vrm, r.reserved_at, m.id AS reserving_id,"
                      + " sum(r.amount) OVER (PARTITION BY l.id, m.id, r.vrm) AS amount,"
                      + " m.public_id AS reserving_public_id,"
                      + " m.assigned_user_id AS reserving_user_id"
                      + " FROM leads l"
                      + " JOIN lead_reservations r ON r.dealership_id = l.dealership_id"
                      + " AND r.lead_id <> l.id AND r.vrm IS NOT NULL AND"
                      + COUNTS
                      + " JOIN leads m ON m.id = r.lead_id AND m.dealership_id = r.dealership_id"
                      + " JOIN pipeline_stages s ON s.id = m.stage_id"
                      + " WHERE l.dealership_id = ? AND l.id = ANY(?)"
                      + " AND l.won_at IS NULL AND l.lost_at IS NULL"
                      + " AND m.won_at IS NULL AND m.lost_at IS NULL AND m.sandbox = l.sandbox"
                      + " AND"
                      + RESERVED_STAGE
                      + " AND (r.vrm = l.vehicle_vrm OR EXISTS (SELECT 1 FROM lead_registrations g"
                      + " WHERE g.dealership_id = l.dealership_id AND g.lead_id = l.id"
                      + " AND g.vrm = r.vrm))"
                      + " ORDER BY l.id, r.reserved_at DESC, r.id DESC LIMIT 2000");
          ps.setLong(1, dealershipId);
          ps.setArray(2, con.createArrayOf("bigint", leadIds.toArray()));
          return ps;
        },
        rs -> {
          out.add(
              new Elsewhere(
                  rs.getLong("for_lead"),
                  rs.getString("vrm"),
                  rs.getBigDecimal("amount"),
                  rs.getTimestamp("reserved_at").toInstant(),
                  rs.getLong("reserving_id"),
                  rs.getObject("reserving_public_id", UUID.class),
                  rs.getObject("reserving_user_id", Long.class)));
        });
    return out;
  }
}
