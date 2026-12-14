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
 * Upgrades a populated {@code V20} database to the latest version ({@code V21}, {@code V21_1}) and
 * checks the expand step: every existing row reads as Cargem's, existing leads are at Rainham,
 * users added after V20 get a membership, and no pre-existing value changes.
 */
@Tag("integration")
class TenancyColumnsUpgradeTest {

  private static final PostgreSQLContainer<?> PG = new PostgreSQLContainer<>("postgres:16-alpine");
  private static final String NEW_COLUMNS =
      " - 'dealership_id' - 'site_id' - 'current_site_id' - 'support_grant_id'";
  private static Map<String, String> beforeUpgrade;

  @BeforeAll
  static void upgradeAPopulatedDatabase() throws Exception {
    PG.start();
    flyway("20").migrate();
    try (Connection c = connect();
        Statement s = c.createStatement()) {
      // Users created after V20 have no membership yet; V21 must give them one.
      s.execute(
          """
          INSERT INTO users (email, username, password_hash, first_name, last_name, status, deleted_at)
          VALUES ('a@x.test', 'late.active',   'x', 'L', 'A', 'ACTIVE',  NULL),
                 ('i@x.test', 'late.invited',  'x', 'L', 'I', 'INVITED', NULL),
                 ('g@x.test', 'late.deleted',  'x', 'L', 'D', 'ACTIVE',  now() - interval '1 hour')
          """);
      s.execute(
          """
          INSERT INTO user_roles (user_id, role_id)
          SELECT u.id, r.id FROM users u JOIN roles r ON r.code = 'CONTROLLER'
          WHERE u.username = 'late.active'
          """);
      s.execute("INSERT INTO customers (first_name, last_name) VALUES ('Existing', 'Customer')");
      s.execute(
          """
          INSERT INTO leads (customer_id, source_id, stage_id)
          SELECT (SELECT min(id) FROM customers),
                 (SELECT min(id) FROM lead_sources),
                 (SELECT min(id) FROM pipeline_stages)
          """);
      s.execute(
          """
          INSERT INTO audit_logs (action, entity_type, outcome)
          VALUES ('USER_CREATED', 'USER', 'SUCCESS')
          """);
      beforeUpgrade = snapshot(c);
    }
    flyway(null).migrate();
  }

  @AfterAll
  static void stop() {
    PG.stop();
  }

  @Test
  @DisplayName("the schema is at V21_1 and every dealership column reads Cargem")
  void everyRowIsCargems() throws Exception {
    assertThat(
            query(
                "SELECT version FROM flyway_schema_history WHERE success"
                    + " ORDER BY installed_rank DESC LIMIT 1"))
        .containsExactly("21.1");
    List<String> tables =
        query(
            "SELECT table_name FROM information_schema.columns WHERE table_schema = 'public'"
                + " AND column_name = 'dealership_id' AND table_name NOT IN"
                + " ('sites', 'dealership_memberships', 'user_sites', 'dealership_access_grants',"
                + " 'user_activity_log', 'user_activity_log_default')");
    assertThat(tables).hasSize(24);
    for (String table : tables) {
      assertThat(
              query(
                  "SELECT count(*) FROM \""
                      + table
                      + "\" x WHERE dealership_id IS DISTINCT FROM"
                      + " (SELECT id FROM dealerships WHERE code = 'CARGEM')"))
          .as(table)
          .containsExactly("0");
    }
    assertThat(query("SELECT count(*) FROM leads WHERE dealership_id IS NOT NULL"))
        .containsExactly("1");
    assertThat(query("SELECT count(*) FROM audit_logs WHERE dealership_id IS NOT NULL"))
        .containsExactly("1");
  }

  @Test
  @DisplayName("existing leads are at the default site; yard areas and vehicles have none")
  void sites() throws Exception {
    assertThat(
            query(
                "SELECT s.code FROM leads l JOIN sites s ON s.id = l.site_id"
                    + " JOIN dealerships d ON d.default_site_id = s.id"))
        .containsExactly("RAINHAM");
    assertThat(query("SELECT count(*) FROM stock_locations WHERE site_id IS NOT NULL"))
        .containsExactly("0");
    assertThat(query("SELECT count(*) FROM stock_locations")).containsExactly("4");
  }

  @Test
  @DisplayName("users added after V20 get a status-validated Cargem membership")
  void lateUsersGetMemberships() throws Exception {
    assertThat(
            query(
                "SELECT u.username || ':' || m.status || ':' || m.site_scope FROM users u"
                    + " JOIN dealership_memberships m ON m.user_id = u.id ORDER BY u.id"))
        .containsExactly(
            "late.active:ACTIVE:ALL", "late.invited:SUSPENDED:ALL", "late.deleted:ENDED:ALL");
    assertThat(
            query(
                "SELECT count(*) FROM user_roles r JOIN dealership_memberships m"
                    + " ON m.user_id = r.user_id AND m.dealership_id = r.dealership_id"))
        .containsExactly("1");
  }

  @Test
  @DisplayName("no pre-existing value changes, and no authority is granted")
  void existingDataIsIntact() throws Exception {
    try (Connection c = connect()) {
      Map<String, String> after = snapshot(c);
      after.keySet().retainAll(beforeUpgrade.keySet());
      Map<String, String> before = new LinkedHashMap<>(beforeUpgrade);
      before.remove("dealership_memberships");
      after.remove("dealership_memberships");
      assertThat(after).isEqualTo(before);
    }
    assertThat(query("SELECT count(*) FROM platform_permission_assignments")).containsExactly("0");
    assertThat(query("SELECT count(*) FROM user_activity_log")).containsExactly("0");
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

  /** Row count and hash of every table's rows, ignoring only the columns V21 adds. */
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
      String row = "(to_jsonb(x)" + NEW_COLUMNS + ")::text";
      try (Statement s = c.createStatement();
          ResultSet rs =
              s.executeQuery(
                  "SELECT count(*) || ':' || md5(coalesce(string_agg("
                      + row
                      + ", '|' ORDER BY "
                      + row
                      + "), '')) FROM \""
                      + table
                      + "\" x")) {
        rs.next();
        result.put(table, rs.getString(1));
      }
    }
    return result;
  }
}
