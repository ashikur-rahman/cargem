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
 * Upgrades a populated {@code V21_1} database to the latest version ({@code V22}, {@code V22_1},
 * {@code V22_2}) and checks the contract step: every dealership column is required with no default,
 * child rows can only point inside their own dealership, roles are keyed by dealership, signed-in
 * sessions are ended, the four named yard areas are placed, and no existing value changes.
 */
@Tag("integration")
class TenancyContractUpgradeTest {

  private static final PostgreSQLContainer<?> PG = new PostgreSQLContainer<>("postgres:16-alpine");
  private static Map<String, String> beforeUpgrade;
  private static long stockLocationsBefore;
  private static String placeholdersBefore;

  @BeforeAll
  static void upgradeAPopulatedDatabase() throws Exception {
    PG.start();
    flyway("21.1").migrate();
    try (Connection c = connect();
        Statement s = c.createStatement()) {
      // Written by the previous application version through the V21 defaults.
      s.execute(
          """
          INSERT INTO users (email, username, password_hash, first_name, last_name, status, deleted_at)
          VALUES ('a@x.test', 'member.active', 'x', 'M', 'A', 'ACTIVE',  NULL),
                 ('l@x.test', 'late.invited',  'x', 'L', 'I', 'INVITED', NULL),
                 ('g@x.test', 'late.deleted',  'x', 'L', 'D', 'ACTIVE',  now() - interval '1 hour')
          """);
      // Only the first has the membership V21 would have given; the others arrived after it.
      s.execute(
          """
          INSERT INTO dealership_memberships (user_id, dealership_id, status, site_scope)
          SELECT u.id, d.id, 'ACTIVE', 'ALL' FROM users u, dealerships d
          WHERE u.username = 'member.active' AND d.code = 'CARGEM'
          """);
      s.execute(
          """
          INSERT INTO user_roles (user_id, role_id)
          SELECT u.id, r.id FROM users u JOIN roles r ON r.code = 'CONTROLLER'
          WHERE u.username = 'member.active'
          """);
      s.execute("INSERT INTO customers (first_name, last_name) VALUES ('Existing', 'Customer')");
      s.execute(
          """
          INSERT INTO leads (customer_id, source_id, stage_id, assigned_user_id)
          SELECT (SELECT min(id) FROM customers),
                 (SELECT min(id) FROM lead_sources),
                 (SELECT min(id) FROM pipeline_stages),
                 (SELECT id FROM users WHERE username = 'member.active')
          """);
      s.execute(
          """
          INSERT INTO audit_logs (action, entity_type, outcome)
          VALUES ('USER_CREATED', 'USER', 'SUCCESS')
          """);
      s.execute(
          """
          INSERT INTO spring_session (primary_id, session_id, creation_time, last_access_time,
                                      max_inactive_interval, expiry_time, principal_name)
          VALUES ('p1', 's1', 0, 0, 1800, 9999999999999, 'member.active')
          """);
      beforeUpgrade = snapshot(c);
      stockLocationsBefore = Long.parseLong(single(c, "SELECT max(id) FROM stock_locations"));
      placeholdersBefore = single(c, placeholderHash());
    }
    // Stops at V22_2: this test verifies the V22 contract. Later migrations (V22_3 adds a catalogue
    // row, V22_4 widens a constraint) are verified by their own tests.
    flyway("22.2").migrate();
  }

  @AfterAll
  static void stop() {
    PG.stop();
  }

  @Test
  @DisplayName("the schema is at V22_2")
  void version() throws Exception {
    assertThat(
            query(
                "SELECT version FROM flyway_schema_history WHERE success"
                    + " ORDER BY installed_rank DESC LIMIT 1"))
        .containsExactly("22.2");
  }

  @Test
  @DisplayName("every dealership column has no default, and only the audit tables may be blank")
  void dealershipColumnsAreRequired() throws Exception {
    assertThat(
            query(
                "SELECT count(*) FROM information_schema.columns WHERE table_schema = 'public'"
                    + " AND column_name = 'dealership_id' AND column_default IS NOT NULL"))
        .containsExactly("0");
    assertThat(
            query(
                "SELECT table_name FROM information_schema.columns WHERE table_schema = 'public'"
                    + " AND column_name = 'dealership_id' AND is_nullable = 'YES' ORDER BY 1"))
        .containsExactly("audit_logs", "user_activity_log", "user_activity_log_default");
    assertThat(
            query(
                "SELECT is_nullable || '/' || coalesce(column_default, '-')"
                    + " FROM information_schema.columns"
                    + " WHERE table_name = 'leads' AND column_name = 'site_id'"))
        .containsExactly("NO/-");
  }

  @Test
  @DisplayName("roles and numbering are keyed by dealership")
  void keysIncludeTheDealership() throws Exception {
    assertThat(primaryKey("user_roles")).isEqualTo("user_id,dealership_id,role_id");
    assertThat(primaryKey("numbering_sequences")).isEqualTo("dealership_id,key");
  }

  @Test
  @DisplayName("child rows are tied to their parent's dealership, and every key is validated")
  void compositeKeysAreInPlaceAndValid() throws Exception {
    assertThat(query("SELECT count(*) FROM pg_constraint WHERE NOT convalidated"))
        .containsExactly("0");
    assertThat(
            query(
                "SELECT conname FROM pg_constraint WHERE contype = 'f'"
                    + " AND confrelid = 'dealership_memberships'::regclass ORDER BY 1"))
        .containsExactly(
            "fk_crm_activities_responsible_membership",
            "fk_lead_assignments_to_membership",
            "fk_leads_assigned_membership",
            "fk_team_members_membership",
            "fk_us_membership",
            "fk_user_roles_membership",
            "fk_vehicles_assigned_membership");
  }

  @Test
  @DisplayName("every user has a membership; a late arrival's follows the account status")
  void everyUserHasAMembership() throws Exception {
    assertThat(
            query(
                "SELECT u.username || ':' || m.status || ':' || m.site_scope FROM users u"
                    + " JOIN dealership_memberships m ON m.user_id = u.id ORDER BY u.id"))
        .containsExactly(
            "member.active:ACTIVE:ALL", "late.invited:SUSPENDED:ALL", "late.deleted:ENDED:ALL");
    assertThat(
            query(
                "SELECT count(*) FROM users u WHERE NOT EXISTS"
                    + " (SELECT 1 FROM dealership_memberships m WHERE m.user_id = u.id)"))
        .containsExactly("0");
  }

  @Test
  @DisplayName("everyone signed in before the upgrade signs in again")
  void sessionsAreEnded() throws Exception {
    assertThat(query("SELECT count(*) FROM spring_session")).containsExactly("0");
  }

  @Test
  @DisplayName(
      "the four named yard areas are at their sites; the V12 placeholders are retired, otherwise unchanged")
  void yardAreas() throws Exception {
    assertThat(
            query(
                "SELECT l.code || '@' || s.code || ':' || l.name FROM stock_locations l"
                    + " JOIN sites s ON s.id = l.site_id ORDER BY s.code"))
        .containsExactly(
            "PREP-SITE-B@BECKTON:Prep Site B",
            "PREP-SITE-A@CANNING_TOWN:Prep Site A",
            "FORECOURT@RAINHAM:Forecourt",
            "STORAGE-SITE@THAMES:Storage Site");
    try (Connection c = connect()) {
      assertThat(single(c, placeholderHash())).isEqualTo(placeholdersBefore);
    }
    assertThat(
            query(
                "SELECT count(*) FROM stock_locations WHERE is_active"
                    + " AND code IN ('FORECOURT-A', 'FORECOURT-B', 'WORKSHOP', 'OFFSITE')"))
        .containsExactly("0");
    assertThat(query("SELECT count(*) FROM vehicles WHERE current_site_id IS NOT NULL"))
        .containsExactly("0");
  }

  @Test
  @DisplayName("no pre-existing value changes, and no authority is granted")
  void existingDataIsIntact() throws Exception {
    try (Connection c = connect()) {
      Map<String, String> after = snapshot(c);
      for (Map<String, String> m : List.of(after, beforeUpgrade)) {
        // Changed on purpose and checked above.
        m.remove("dealership_memberships");
        m.remove("spring_session");
        m.remove("stock_locations");
      }
      after.keySet().retainAll(beforeUpgrade.keySet());
      assertThat(after).isEqualTo(new LinkedHashMap<>(beforeUpgrade));
    }
    assertThat(query("SELECT count(*) FROM platform_permission_assignments")).containsExactly("0");
  }

  // ---- helpers --------------------------------------------------------------------------------

  private static String placeholderHash() {
    return "SELECT count(*) || ':' || md5(string_agg((to_jsonb(x) - 'is_active')::text, '|' ORDER BY id))"
        + " FROM stock_locations x WHERE id <= "
        + stockLocationsBefore;
  }

  private static String primaryKey(String table) throws Exception {
    return String.join(
        ",",
        query(
            "SELECT a.attname FROM pg_constraint c"
                + " JOIN LATERAL unnest(c.conkey) WITH ORDINALITY k(attnum, n) ON true"
                + " JOIN pg_attribute a ON a.attrelid = c.conrelid AND a.attnum = k.attnum"
                + " WHERE c.contype = 'p' AND c.conrelid = '"
                + table
                + "'::regclass ORDER BY k.n"));
  }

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

  private static String single(Connection c, String sql) throws Exception {
    try (Statement s = c.createStatement();
        ResultSet rs = s.executeQuery(sql)) {
      rs.next();
      return rs.getString(1);
    }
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

  /** Row count and hash of every table's rows. */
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
      result.put(
          table,
          single(
              c,
              "SELECT count(*) || ':' || md5(coalesce(string_agg(to_jsonb(x)::text, '|'"
                  + " ORDER BY to_jsonb(x)::text), '')) FROM \""
                  + table
                  + "\" x"));
    }
    return result;
  }
}
