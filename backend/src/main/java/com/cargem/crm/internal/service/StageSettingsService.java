package com.cargem.crm.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.crm.api.CrmDtos;
import com.cargem.identity.api.IdentityPort;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * ADR-143 (user 28 Dec 12:36): the lead board's stages, their titles and their targets in clock
 * hours, read and changed by a holder of {@code crm.configure}. Since 28 Dec 13:13 the order of the
 * working stages is a setting too; a final stage stays last and codes never change.
 */
@Service
public class StageSettingsService {

  static final int MAX_HOURS = 8760;

  private final JdbcTemplate jdbc;
  private final IdentityPort identity;
  private final AuditPort audit;

  public StageSettingsService(JdbcTemplate jdbc, IdentityPort identity, AuditPort audit) {
    this.jdbc = jdbc;
    this.identity = identity;
    this.audit = audit;
  }

  /** EP-LBC-031: the lead board's active stages in board order. */
  @Transactional(readOnly = true)
  public List<CrmDtos.StageSetting> list() {
    return jdbc.query(
        """
        SELECT code, label, position, target_hours, warning_hours, is_terminal, version
          FROM pipeline_stages
         WHERE dealership_id = ? AND board = 'LEAD' AND is_active
         ORDER BY position
        """,
        (rs, i) ->
            new CrmDtos.StageSetting(
                rs.getString("code"),
                rs.getString("label"),
                rs.getShort("position"),
                (Short) rs.getObject("target_hours", Short.class),
                rs.getShort("warning_hours"),
                rs.getBoolean("is_terminal"),
                rs.getInt("version")),
        dealership());
  }

  /**
   * EP-LBC-032: change titles and targets. All or nothing: one stale version, unknown code or value
   * out of range refuses the whole request. Each changed stage is audited.
   */
  @Transactional
  public List<CrmDtos.StageSetting> update(CrmDtos.StageSettingsUpdate request) {
    if (request == null || request.stages() == null || request.stages().isEmpty()) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "Name at least one stage");
    }
    long dealership = dealership();
    Map<String, CrmDtos.StageSetting> current = new LinkedHashMap<>();
    for (CrmDtos.StageSetting s : lockAll(dealership)) {
      current.put(s.code(), s);
    }
    for (CrmDtos.StageSettingChange change : request.stages()) {
      CrmDtos.StageSetting before = current.get(change.code());
      if (before == null) {
        throw new DomainException(ErrorCode.NOT_FOUND, "No such stage");
      }
      if (change.version() == null || change.version() != before.version()) {
        throw new DomainException(ErrorCode.VERSION_CONFLICT);
      }
      String label = change.label() == null ? "" : change.label().strip();
      if (label.isEmpty() || label.length() > 80) {
        throw new DomainException(
            ErrorCode.VALIDATION_FAILED, "A stage title needs 1 to 80 characters");
      }
      Short target = change.targetHours();
      if (before.terminal() && target != null) {
        throw new DomainException(ErrorCode.VALIDATION_FAILED, "A final stage has no target");
      }
      if (target != null && (target < 1 || target > MAX_HOURS)) {
        throw new DomainException(
            ErrorCode.VALIDATION_FAILED, "A target must be between 1 and " + MAX_HOURS + " hours");
      }
      short warning = change.warningHours() == null ? before.warningHours() : change.warningHours();
      if (warning < 0 || warning > MAX_HOURS) {
        throw new DomainException(
            ErrorCode.VALIDATION_FAILED,
            "The warning must be between 0 and " + MAX_HOURS + " hours");
      }
      boolean same =
          label.equals(before.label())
              && java.util.Objects.equals(target, before.targetHours())
              && warning == before.warningHours();
      if (same) {
        continue;
      }
      jdbc.update(
          """
          UPDATE pipeline_stages
             SET label = ?, target_hours = ?, warning_hours = ?, version = version + 1
           WHERE dealership_id = ? AND board = 'LEAD' AND code = ?
          """,
          label,
          target,
          warning,
          dealership,
          change.code());
      Map<String, Object> changes = new LinkedHashMap<>();
      if (!label.equals(before.label())) {
        changes.put("label", before.label() + " -> " + label);
      }
      if (!java.util.Objects.equals(target, before.targetHours())) {
        changes.put("targetHours", before.targetHours() + " -> " + target);
      }
      if (warning != before.warningHours()) {
        changes.put("warningHours", before.warningHours() + " -> " + warning);
      }
      changes.put("stage", change.code());
      audit.record(
          AuditAction.SETTING_CHANGED, "CRM_STAGE", dealership, null, "lead stage", changes);
    }
    if (request.order() != null) {
      reorder(dealership, current, request);
    }
    return list();
  }

  /**
   * The working stages in the order given, numbered from 1; the final stages keep their order after
   * them. Every stage named must have come with its version in the same request.
   */
  private void reorder(
      long dealership,
      Map<String, CrmDtos.StageSetting> current,
      CrmDtos.StageSettingsUpdate request) {
    List<String> working =
        current.values().stream()
            .filter(s -> !s.terminal())
            .map(CrmDtos.StageSetting::code)
            .toList();
    List<String> order = request.order();
    if (order.size() != working.size()
        || new java.util.HashSet<>(order).size() != order.size()
        || !new java.util.HashSet<>(order).equals(new java.util.HashSet<>(working))) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "The order must name every working stage once");
    }
    java.util.Set<String> versioned = new java.util.HashSet<>();
    request.stages().forEach(c -> versioned.add(c.code()));
    if (!versioned.containsAll(order)) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "Send each reordered stage with its version");
    }
    if (order.equals(working)) {
      return;
    }
    List<String> all = new java.util.ArrayList<>(order);
    current.values().stream()
        .filter(CrmDtos.StageSetting::terminal)
        .map(CrmDtos.StageSetting::code)
        .forEach(all::add);
    for (int i = 0; i < all.size(); i++) {
      short position = (short) (i + 1);
      if (current.get(all.get(i)).position() != position) {
        jdbc.update(
            "UPDATE pipeline_stages SET position = ?, version = version + 1"
                + " WHERE dealership_id = ? AND board = 'LEAD' AND code = ?",
            position,
            dealership,
            all.get(i));
      }
    }
    audit.record(
        AuditAction.SETTING_CHANGED,
        "CRM_STAGE",
        dealership,
        null,
        "lead stage order",
        Map.of("order", String.join(",", working) + " -> " + String.join(",", order)));
  }

  private List<CrmDtos.StageSetting> lockAll(long dealership) {
    return jdbc.query(
        """
        SELECT code, label, position, target_hours, warning_hours, is_terminal, version
          FROM pipeline_stages
         WHERE dealership_id = ? AND board = 'LEAD' AND is_active
         ORDER BY position
           FOR UPDATE
        """,
        (rs, i) ->
            new CrmDtos.StageSetting(
                rs.getString("code"),
                rs.getString("label"),
                rs.getShort("position"),
                (Short) rs.getObject("target_hours", Short.class),
                rs.getShort("warning_hours"),
                rs.getBoolean("is_terminal"),
                rs.getInt("version")),
        dealership);
  }

  private long dealership() {
    return identity
        .currentUser()
        .map(IdentityPort.CurrentUser::dealershipId)
        .orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED));
  }
}
