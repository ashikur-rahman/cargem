package com.cargem.platform;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Upgrades a database that already holds users from {@code V19_1} to exactly {@code V20} and checks
 * the existing-user strategy: one Cargem membership each, ALL-site access, status validated first,
 * and no existing row changed. A clean database cannot show this, because it has no users when V20
 * runs.
 */
@Tag("integration")
class TenancyFoundationUpgradeTest {

  private static final PostgreSQLContainer<?> PG = new PostgreSQLContainer<>("postgres:16-alpine");
  private static Map<String, String> beforeUpgrade;

  @BeforeAll
  static void upgradeAPopulatedDatabase() throws Exception {
    PG.start();
    flyway("19.1").migrate();
    try (Connection c = connect();
        Statement s = c.createStatement()) {
      s.execute(
          """
          INSERT INTO users (email, username, password_hash, first_name, last_name, status, deleted_at)
          VALUES ('a@x.test', 'active.one',    'x', 'A', 'One', 'ACTIVE',    NULL),
                 (NULL,       'active.noemail','x', 'A', 'Two', 'ACTIVE',    NULL),
                 ('i@x.test', 'invited.one',   'x', 'I', 'One', 'INVITED',   NULL),
                 ('s@x.test', 'suspended.one', 'x', 'S', 'One', 'SUSPENDED', NULL),
                 ('d@x.test', 'disabled.one',  'x', 'D', 'One', 'DISABLED',  NULL),
                 ('g@x.test', 'deleted.one',   'x', 'G', 'One', 'ACTIVE',    now() - interval '1 day')
          """);
      s.execute(
          """
          INSERT INTO user_roles (user_id, role_id)
          SELECT u.id, r.id FROM users u JOIN roles r ON r.code = 'SYSTEM_ADMIN'
          WHERE u.username = 'active.one'
          """);
      beforeUpgrade = snapshot(c);
    }
    flyway("20").migrate();
  }

  @AfterAll
  static void stop() {
    PG.stop();
  }

  @Test
  @DisplayName("every existing user gets one Cargem membership with ALL-site access")
  void everyUserGetsOneCargemMembership() throws Exception {
    assertThat(
            query(
                "SELECT count(*) FROM users u JOIN dealership_memberships m ON m.user_id = u.id"
                    + " JOIN dealerships d ON d.id = m.dealership_id"
                    + " WHERE d.code = 'CARGEM' AND m.site_scope = 'ALL'"))
        .containsExactly("6");
    assertThat(query("SELECT count(*) FROM dealership_memberships")).containsExactly("6");
    assertThat(query("SELECT count(*) FROM user_sites")).containsExactly("0");
  }

  @Test
  @DisplayName("only a live ACTIVE account receives an ACTIVE membership")
  void accountStatusIsValidatedFirst() throws Exception {
    assertThat(
            query(
                "SELECT u.username || ':' || m.status FROM users u"
                    + " JOIN dealership_memberships m ON m.user_id = u.id ORDER BY u.id"))
        .containsExactly(
            "active.one:ACTIVE",
            "active.noemail:ACTIVE",
            "invited.one:SUSPENDED",
            "suspended.one:SUSPENDED",
            "disabled.one:SUSPENDED",
            "deleted.one:ENDED");
    assertThat(
            query(
                "SELECT count(*) FROM dealership_memberships m JOIN users u ON u.id = m.user_id"
                    + " WHERE m.status = 'ENDED' AND m.ended_at = u.deleted_at"))
        .containsExactly("1");
  }

  @Test
  @DisplayName("no existing row in any pre-V20 table is changed, and no authority is granted")
  void existingDataIsIntact() throws Exception {
    try (Connection c = connect()) {
      Map<String, String> after = snapshot(c);
      after.keySet().retainAll(beforeUpgrade.keySet());
      assertThat(after).isEqualTo(beforeUpgrade);
    }
    assertThat(query("SELECT count(*) FROM platform_permission_assignments")).containsExactly("0");
    assertThat(query("SELECT count(*) FROM dealership_access_grants")).containsExactly("0");
  }

  @Test
  @DisplayName("the schema is at V20, Cargem owns four sites and Rainham is the default")
  void seedsArePresent() throws Exception {
    assertThat(
            query(
                "SELECT version FROM flyway_schema_history WHERE success"
                    + " ORDER BY installed_rank DESC LIMIT 1"))
        .containsExactly("20");
    assertThat(
            query(
                "SELECT s.code FROM dealerships d JOIN sites s ON s.id = d.default_site_id"
                    + " WHERE d.code = 'CARGEM'"))
        .containsExactly("RAINHAM");
    assertThat(query("SELECT count(*) FROM sites")).containsExactly("4");
  }

  // ---- helpers --------------------------------------------------------------------------------

  private static Flyway flyway(String target) {
    var config =
        Flyway.configure()
            .dataSource(PG.getJdbcUrl(), PG.getUsername(), PG.getPassword())
            .locations("classpath:db/migration");
    if (target != null) {
      config.target(target);
    }
    return config.load();
  }

  private static Connection connect() throws Exception {
    return DriverManager.getConnection(PG.getJdbcUrl(), PG.getUsername(), PG.getPassword());
  }

  private static List<String> query(String sql) throws Exception {
    List<String> rows = new ArrayList<>();
    try (Connection c = connect();
        Statement s = c.createStatement();
        ResultSet rs = s.executeQuery(sql)) {
      while (rs.next()) {
        rows.add(rs.getString(1));
      }
    }
    return rows;
  }

  /** Row count and content hash of every table, so any change to existing data is visible. */
  private static Map<String, String> snapshot(Connection c) throws Exception {
    List<String> tables = new ArrayList<>();
    try (Statement s = c.createStatement();
        ResultSet rs =
            s.executeQuery(
                "SELECT tablename FROM pg_tables WHERE schemaname = 'public'"
                    + " AND tablename <> 'flyway_schema_history' ORDER BY 1")) {
      while (rs.next()) {
        tables.add(rs.getString(1));
      }
    }
    Map<String, String> result = new LinkedHashMap<>();
    for (String table : tables) {
      try (Statement s = c.createStatement();
          ResultSet rs =
              s.executeQuery(
                  "SELECT count(*) || ':' || md5(coalesce(string_agg(x::text, '|' ORDER BY"
                      + " x::text), '')) FROM \""
                      + table
                      + "\" x")) {
        rs.next();
        result.put(table, rs.getString(1));
      }
    }
    return result;
  }
}
