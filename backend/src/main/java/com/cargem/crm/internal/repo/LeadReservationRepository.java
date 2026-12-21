package com.cargem.crm.internal.repo;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Reservations that lead emails reported (ADR-136), one row per email. A lead counts as
 * <em>reserved</em> while it is not lost and stands at Reserved / Deposit or a later stage
 * (Handover, Won); a dealership without that stage counts every lead that is not lost. Every query
 * names the dealership (ADR-045).
 */
@Repository
public class LeadReservationRepository {

  /** A lead's own reservation. */
  public record Row(long leadId, String vrm, BigDecimal amount, Instant reservedAt) {}

  /** A reservation on another open, reserved lead for one of {@code forLeadId}'s registrations. */
  public record Elsewhere(
      long forLeadId,
      String vrm,
      BigDecimal amount,
      Instant reservedAt,
      long reservingLeadId,
      UUID reservingPublicId,
      Long reservingAssignedUserId) {}

  /** Another open lead on a registration, and whether it is reserved itself. */
  public record OpenLead(
      long leadId, UUID publicId, Long assignedUserId, boolean reserved, Instant createdAt) {}

  /** True when the stage aliased {@code s} is Reserved / Deposit or later. */
  private static final String RESERVED_STAGE =
      " NOT EXISTS (SELECT 1 FROM pipeline_stages rs WHERE rs.dealership_id = s.dealership_id"
          + " AND rs.board = 'LEAD' AND rs.code = 'RESERVED_DEPOSIT' AND rs.position > s.position)";

  private final JdbcTemplate jdbc;

  public LeadReservationRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /** Records an email's reservation; false when that email's reservation is already recorded. */
  public boolean add(
      long dealershipId,
      long leadId,
      String vrm,
      BigDecimal amount,
      Instant reservedAt,
      Long ingestionId,
      Instant at) {
    return jdbc.update(
            "INSERT INTO lead_reservations (dealership_id, lead_id, vrm, amount, reserved_at,"
                + " ingestion_id, recorded_at) VALUES (?, ?, ?, ?, ?, ?, ?)"
                + " ON CONFLICT (ingestion_id) DO NOTHING",
            dealershipId,
            leadId,
            vrm,
            amount,
            Timestamp.from(reservedAt),
            ingestionId,
            Timestamp.from(at))
        > 0;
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
                  "SELECT DISTINCT ON (r.lead_id) r.lead_id, r.vrm, r.amount, r.reserved_at"
                      + " FROM lead_reservations r"
                      + " JOIN leads l ON l.id = r.lead_id AND l.dealership_id = r.dealership_id"
                      + " JOIN pipeline_stages s ON s.id = l.stage_id"
                      + " WHERE r.dealership_id = ? AND r.lead_id = ANY(?) AND l.lost_at IS NULL"
                      + " AND"
                      + RESERVED_STAGE
                      + " ORDER BY r.lead_id, r.reserved_at DESC, r.id DESC");
          ps.setLong(1, dealershipId);
          ps.setArray(2, con.createArrayOf("bigint", leadIds.toArray()));
          return ps;
        },
        rs -> {
          long leadId = rs.getLong("lead_id");
          out.put(
              leadId,
              new Row(
                  leadId,
                  rs.getString("vrm"),
                  rs.getBigDecimal("amount"),
                  rs.getTimestamp("reserved_at").toInstant()));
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
            + " AND r.lead_id = l.id) AND"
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
                  "SELECT l.id AS for_lead, r.vrm, r.amount, r.reserved_at, m.id AS reserving_id,"
                      + " m.public_id AS reserving_public_id,"
                      + " m.assigned_user_id AS reserving_user_id"
                      + " FROM leads l"
                      + " JOIN lead_reservations r ON r.dealership_id = l.dealership_id"
                      + " AND r.lead_id <> l.id AND r.vrm IS NOT NULL"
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
