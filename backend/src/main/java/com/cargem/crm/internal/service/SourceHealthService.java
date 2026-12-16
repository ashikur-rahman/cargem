package com.cargem.crm.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.crm.api.CrmDtos;
import com.cargem.identity.api.IdentityPort;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Quiet lead sources (ADR-107, CRM-R-12). Last success is the latest lead that arrived by email or
 * API; a lead typed by staff never counts. Status is derived on every read, never stored.
 */
@Service
public class SourceHealthService {

  /** The window for a source that has produced an automatic lead and has none set. */
  static final int DEFAULT_HOURS = 48;

  private final JdbcTemplate jdbc;
  private final IdentityPort identity;
  private final AuditPort audit;
  private final Clock clock;

  public SourceHealthService(
      JdbcTemplate jdbc, IdentityPort identity, AuditPort audit, Clock clock) {
    this.jdbc = jdbc;
    this.identity = identity;
    this.audit = audit;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public List<CrmDtos.SourceHealth> list() {
    long dealership = dealershipId();
    Instant now = clock.instant();
    return jdbc.query(
        "SELECT s.code, s.label, s.quiet_after_hours, s.weight,"
            + " max(t.touched_at) FILTER (WHERE t.channel IN ('EMAIL', 'API')) AS last_auto,"
            + " count(DISTINCT t.lead_id) FILTER (WHERE t.touched_at >= ?) AS last7"
            + " FROM lead_sources s"
            + " LEFT JOIN lead_source_touches t"
            + "   ON t.source_id = s.id AND t.dealership_id = s.dealership_id"
            + " WHERE s.dealership_id = ? AND s.is_active"
            + " GROUP BY s.id, s.code, s.label, s.quiet_after_hours, s.weight"
            + " ORDER BY s.code",
        (rs, i) -> {
          Timestamp last = rs.getTimestamp("last_auto");
          Integer set = (Integer) rs.getObject("quiet_after_hours", Integer.class);
          Integer effective =
              set != null ? (set == 0 ? null : set) : (last != null ? DEFAULT_HOURS : null);
          String status;
          if (effective == null) {
            status = "NOT_WATCHED";
          } else if (last == null
              || Duration.between(last.toInstant(), now).compareTo(Duration.ofHours(effective))
                  > 0) {
            status = "QUIET";
          } else {
            status = "OK";
          }
          return new CrmDtos.SourceHealth(
              rs.getString("code"),
              rs.getString("label"),
              last == null ? null : last.toInstant(),
              rs.getLong("last7"),
              set,
              effective,
              status,
              rs.getInt("weight"));
        },
        Timestamp.from(now.minus(Duration.ofDays(7))),
        dealership);
  }

  @Transactional
  public List<CrmDtos.SourceHealth> setWindow(String code, Integer hours) {
    long dealership = dealershipId();
    String normalised = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT id, quiet_after_hours FROM lead_sources WHERE dealership_id = ? AND code = ?",
            dealership,
            normalised);
    if (rows.isEmpty()) {
      throw new DomainException(ErrorCode.NOT_FOUND, "Lead source not found");
    }
    long id = ((Number) rows.get(0).get("id")).longValue();
    Object before = rows.get(0).get("quiet_after_hours");
    jdbc.update(
        "UPDATE lead_sources SET quiet_after_hours = ? WHERE id = ? AND dealership_id = ?",
        hours,
        id,
        dealership);
    Map<String, Object> changes = new HashMap<>();
    changes.put(
        "quietAfterHours",
        (before == null ? "default" : before) + " -> " + (hours == null ? "default" : hours));
    audit.record(AuditAction.SETTING_CHANGED, "LEAD_SOURCE", id, null, null, changes);
    return list();
  }

  /**
   * EP-LBC-019 (ADR-053): a source's weight. Automatic assignment takes heavier sources first and
   * rotates each weight separately (ADR-103), so this changes order and turns, never frequency.
   */
  @Transactional
  public List<CrmDtos.SourceHealth> setWeight(String code, int weight) {
    long dealership = dealershipId();
    String normalised = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT id, weight FROM lead_sources WHERE dealership_id = ? AND code = ?",
            dealership,
            normalised);
    if (rows.isEmpty()) {
      throw new DomainException(ErrorCode.NOT_FOUND, "Lead source not found");
    }
    long id = ((Number) rows.get(0).get("id")).longValue();
    Object before = rows.get(0).get("weight");
    jdbc.update(
        "UPDATE lead_sources SET weight = ? WHERE id = ? AND dealership_id = ?",
        weight,
        id,
        dealership);
    Map<String, Object> changes = new HashMap<>();
    changes.put("weight", before + " -> " + weight);
    audit.record(AuditAction.SETTING_CHANGED, "LEAD_SOURCE", id, null, null, changes);
    return list();
  }

  private long dealershipId() {
    return identity
        .currentUser()
        .map(IdentityPort.CurrentUser::dealershipId)
        .orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED));
  }
}
