package com.cargem.crm.internal.repo;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Every registration a lead has had (ADR-134). The primary one is {@code leads.vehicle_vrm}; this
 * table is the list. Every query names the dealership (ADR-045).
 */
@Repository
public class LeadRegistrationRepository {

  public record Row(String vrm, String origin, Instant addedAt, Long addedBy) {}

  private final JdbcTemplate jdbc;

  public LeadRegistrationRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /** Adds the registration to the lead; a registration it already has is left as it is. */
  public boolean add(
      long dealershipId, long leadId, String vrm, String origin, Long addedBy, Instant at) {
    return jdbc.update(
            "INSERT INTO lead_registrations (dealership_id, lead_id, vrm, origin, added_at,"
                + " added_by) VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT (lead_id, vrm) DO NOTHING",
            dealershipId,
            leadId,
            vrm,
            origin,
            Timestamp.from(at),
            addedBy)
        > 0;
  }

  public List<Row> list(long dealershipId, long leadId) {
    return jdbc.query(
        "SELECT vrm, origin, added_at, added_by FROM lead_registrations"
            + " WHERE dealership_id = ? AND lead_id = ? ORDER BY added_at, id",
        (rs, i) ->
            new Row(
                rs.getString("vrm"),
                rs.getString("origin"),
                rs.getTimestamp("added_at").toInstant(),
                (Long) rs.getObject("added_by", Long.class)),
        dealershipId,
        leadId);
  }

  public boolean has(long dealershipId, long leadId, String vrm) {
    Boolean found =
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM lead_registrations"
                + " WHERE dealership_id = ? AND lead_id = ? AND vrm = ?)",
            Boolean.class,
            dealershipId,
            leadId,
            vrm);
    return Boolean.TRUE.equals(found);
  }
}
