package com.cargem.support;

import com.cargem.crm.internal.service.ApiKeyService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * A second dealership, configured the way Cargem is, for the isolation tests (V22, ADR-096).
 *
 * <p>The CRM reference data (lead sources, stages, lost reasons) is copied from Cargem, so the only
 * difference between the two dealerships is which one a row belongs to. That makes every refusal a
 * test of the boundary, not of missing configuration.
 */
@Component
public class SecondDealership {

  /** The second dealership, its default site and one further site. */
  public record Ids(long id, long defaultSiteId, long secondSiteId) {}

  private final JdbcTemplate jdbc;

  public SecondDealership(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public Ids create() {
    long cargem = cargemId();
    long id =
        jdbc.queryForObject(
            "INSERT INTO dealerships (code, name) VALUES ('OTHER', 'Other Motors') RETURNING id",
            Long.class);
    long main = site(id, "O_MAIN", "Other Main");
    long yard = site(id, "O_YARD", "Other Yard");
    jdbc.update("UPDATE dealerships SET default_site_id = ? WHERE id = ?", main, id);

    jdbc.update(
        """
        INSERT INTO lead_sources (dealership_id, code, label, weight, is_active)
        SELECT ?, code, label, weight, is_active FROM lead_sources WHERE dealership_id = ?
        """,
        id,
        cargem);
    jdbc.update(
        """
        INSERT INTO pipeline_stages (dealership_id, board, code, label, position, probability,
                                     max_days, warning_days, notifications_enabled, is_terminal,
                                     is_active)
        SELECT ?, board, code, label, position, probability, max_days, warning_days,
               notifications_enabled, is_terminal, is_active
        FROM pipeline_stages WHERE dealership_id = ?
        """,
        id,
        cargem);
    jdbc.update(
        """
        INSERT INTO lost_reasons (dealership_id, code, label, is_active)
        SELECT ?, code, label, is_active FROM lost_reasons WHERE dealership_id = ?
        """,
        id,
        cargem);
    return new Ids(id, main, yard);
  }

  /**
   * A partner API client of the given dealership with a known key, holding both intake scopes.
   * Returns the raw key, which the API would show only once.
   */
  public String apiClient(long dealershipId, String name) {
    long client =
        jdbc.queryForObject(
            """
            INSERT INTO api_clients (dealership_id, name, scopes, sandbox, active)
            VALUES (?, ?, 'leads:write,leads:read', false, true) RETURNING id
            """,
            Long.class,
            dealershipId,
            name);
    String raw = "cgk_live_" + name.toLowerCase().replaceAll("[^a-z0-9]", "") + "0123456789abcdef";
    jdbc.update(
        "INSERT INTO api_client_keys (client_id, key_prefix, key_hash, label) VALUES (?, ?, ?, ?)",
        client,
        raw.substring(0, 12),
        ApiKeyService.sha256(raw),
        "test");
    return raw;
  }

  /**
   * Removes every dealership but Cargem and all it held. Users, their memberships and roles, leads
   * and the audit trail go the way {@link IntegrationTestBase} already clears them.
   */
  public void removeAllButCargem() {
    jdbc.execute("TRUNCATE TABLE audit_logs, user_activity_log");
    jdbc.execute("TRUNCATE TABLE users RESTART IDENTITY CASCADE");
    long cargem = cargemId();
    for (String table :
        new String[] {
          "customer_vehicle_interests",
          "customers",
          "dealership_access_grants",
          "stage_automations",
          "lead_sources",
          "integration_connectors",
          "pipeline_stages",
          "lost_reasons"
        }) {
      jdbc.update("DELETE FROM " + table + " WHERE dealership_id <> ?", cargem);
    }
    jdbc.update(
        "DELETE FROM api_client_keys WHERE client_id IN"
            + " (SELECT id FROM api_clients WHERE dealership_id <> ?)",
        cargem);
    jdbc.update("DELETE FROM api_clients WHERE dealership_id <> ?", cargem);
    jdbc.update("DELETE FROM api_client_keys WHERE label = 'test'");
    jdbc.update("DELETE FROM api_clients WHERE name LIKE 'Test %'");
    jdbc.update("UPDATE dealerships SET default_site_id = NULL WHERE id <> ?", cargem);
    jdbc.update("DELETE FROM sites WHERE dealership_id <> ?", cargem);
    jdbc.update("DELETE FROM dealerships WHERE id <> ?", cargem);
  }

  public long cargemId() {
    return jdbc.queryForObject("SELECT id FROM dealerships WHERE code = 'CARGEM'", Long.class);
  }

  private long site(long dealership, String code, String name) {
    return jdbc.queryForObject(
        "INSERT INTO sites (dealership_id, code, name) VALUES (?, ?, ?) RETURNING id",
        Long.class,
        dealership,
        code,
        name);
  }
}
