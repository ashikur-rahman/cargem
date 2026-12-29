package com.cargem.documents.internal.service;

import com.cargem.crm.api.FinanceProgressPort;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Tells CRM which leads have finance under way or approved (ADR-149). */
@Component
class FinanceProgressAdapter implements FinanceProgressPort {

  private final JdbcTemplate jdbc;

  FinanceProgressAdapter(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  @Transactional(readOnly = true)
  public Map<Long, String> underWay(long dealershipId, Collection<Long> leadIds) {
    Map<Long, String> out = new HashMap<>();
    if (leadIds.isEmpty()) {
      return out;
    }
    jdbc.query(
        con -> {
          var ps =
              con.prepareStatement(
                  "SELECT lead_id, status FROM finance_applications WHERE dealership_id = ?"
                      + " AND status IN ('IN_PROGRESS', 'APPROVED') AND lead_id = ANY(?)");
          ps.setLong(1, dealershipId);
          ps.setArray(2, con.createArrayOf("bigint", leadIds.toArray()));
          return ps;
        },
        rs -> {
          out.put(rs.getLong("lead_id"), rs.getString("status"));
        });
    return out;
  }
}
