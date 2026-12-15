package com.cargem.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cargem.support.IntegrationTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * V20 tenancy foundation, verified against the migrated PostgreSQL schema (TENANCY_DESIGN_REVIEW
 * rev 7, MD-01, MD-08, ADR-094). The application does not read these tables yet, so the behaviour
 * under test is the schema itself: seeds, constraints and the separation of platform authority.
 */
@Tag("integration")
class TenancyFoundationSchemaTest extends IntegrationTestBase {

  @AfterEach
  void removeTestTenancyRows() {
    // DELETE, not TRUNCATE: audit_logs references dealership_access_grants (V21).
    for (String table :
        new String[] {
          "dealership_access_grants",
          "platform_permission_assignments",
          "user_sites",
          "user_roles",
          "dealership_memberships"
        }) {
      jdbc.update("DELETE FROM " + table);
    }
    jdbc.update("UPDATE dealerships SET default_site_id = NULL WHERE code <> 'CARGEM'");
    jdbc.update(
        "DELETE FROM sites WHERE dealership_id IN (SELECT id FROM dealerships WHERE code <> 'CARGEM')");
    jdbc.update("DELETE FROM dealerships WHERE code <> 'CARGEM'");
  }

  // ---- seeds ----------------------------------------------------------------------------------

  @Test
  @DisplayName("Cargem is the only dealership and owns exactly the four approved sites")
  void fourSitesBelongToCargem() {
    assertThat(jdbc.queryForList("SELECT code FROM dealerships", String.class))
        .containsExactly("CARGEM");
    assertThat(
            jdbc.queryForList(
                "SELECT s.code FROM sites s JOIN dealerships d ON d.id = s.dealership_id"
                    + " WHERE d.code = 'CARGEM' AND s.active ORDER BY s.id",
                String.class))
        .containsExactly("RAINHAM", "BECKTON", "CANNING_TOWN", "THAMES");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM sites", Integer.class)).isEqualTo(4);
  }

  @Test
  @DisplayName("Rainham is Cargem's default site, held as data")
  void rainhamIsTheDefaultSite() {
    assertThat(
            jdbc.queryForObject(
                "SELECT s.code FROM dealerships d JOIN sites s ON s.id = d.default_site_id"
                    + " WHERE d.code = 'CARGEM'",
                String.class))
        .isEqualTo("RAINHAM");
  }

  @Test
  @DisplayName("no yard area is placed at a site except the four the user named (V22_1, TQ-5)")
  void stockLocationsHaveNoSite() {
    assertThat(
            jdbc.queryForObject(
                """
                SELECT count(*) FROM stock_locations
                WHERE site_id IS NOT NULL
                  AND code NOT IN ('FORECOURT', 'PREP-SITE-B', 'PREP-SITE-A', 'STORAGE-SITE')
                """,
                Integer.class))
        .isZero();
  }

  @Test
  @DisplayName("a dealership's default site must be one of its own sites")
  void defaultSiteMustBelongToTheSameDealership() {
    long other = createDealership("OTHER");
    long rainham = siteId("CARGEM", "RAINHAM");
    assertThatThrownBy(
            () ->
                jdbc.update(
                    "UPDATE dealerships SET default_site_id = ? WHERE id = ?", rainham, other))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  @DisplayName("site coordinates come as a pair, within range, and a radius needs a position")
  void siteGeographyIsValidated() {
    long other = createDealership("OTHER");
    assertThatThrownBy(() -> insertSite(other, "A1", "51.5", null, null))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> insertSite(other, "A2", "91", "0.1", null))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> insertSite(other, "A3", null, null, 200))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> insertSite(other, "A4", "51.5", "0.1", 0))
        .isInstanceOf(DataIntegrityViolationException.class);
    insertSite(other, "A5", "51.519000", "0.188000", 250);
    assertThat(
            jdbc.queryForObject(
                "SELECT geo_radius_m FROM sites WHERE dealership_id = ? AND code = 'A5'",
                Integer.class,
                other))
        .isEqualTo(250);
  }

  // ---- memberships and site access ------------------------------------------------------------

  @Test
  @DisplayName("a user holds at most one live dealership membership")
  void oneLiveMembershipPerUser() {
    long user = userId("member.one@example.test");
    long cargem = dealershipId("CARGEM");
    long other = createDealership("OTHER");
    insertMembership(user, cargem, "ACTIVE");

    assertThatThrownBy(() -> insertMembership(user, other, "ACTIVE"))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> insertMembership(user, other, "SUSPENDED"))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  @DisplayName("an ended membership does not block a move to another dealership")
  void endedMembershipAllowsAMove() {
    long user = userId("mover@example.test");
    long cargem = dealershipId("CARGEM");
    long other = createDealership("OTHER");
    insertMembership(user, cargem, "ACTIVE");
    jdbc.update(
        "UPDATE dealership_memberships SET status = 'ENDED', ended_at = now(),"
            + " end_reason = 'moved' WHERE user_id = ?",
        user);
    insertMembership(user, other, "ACTIVE");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM dealership_memberships WHERE user_id = ?",
                Integer.class,
                user))
        .isEqualTo(2);
  }

  @Test
  @DisplayName("one row per user and dealership; ENDED requires an end time")
  void membershipConstraints() {
    long user = userId("rows@example.test");
    long cargem = dealershipId("CARGEM");
    assertThatThrownBy(
            () ->
                jdbc.update(
                    "INSERT INTO dealership_memberships (user_id, dealership_id, status)"
                        + " VALUES (?, ?, 'ENDED')",
                    user,
                    cargem))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(
            () ->
                jdbc.update(
                    "INSERT INTO dealership_memberships (user_id, dealership_id, site_scope)"
                        + " VALUES (?, ?, 'SOME')",
                    user,
                    cargem))
        .isInstanceOf(DataIntegrityViolationException.class);
    insertMembership(user, cargem, "ACTIVE");
    jdbc.update(
        "UPDATE dealership_memberships SET status = 'ENDED', ended_at = now() WHERE user_id = ?",
        user);
    assertThatThrownBy(() -> insertMembership(user, cargem, "ACTIVE"))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  @DisplayName("site access needs a membership of the site's own dealership")
  void siteAccessStaysInsideTheDealership() {
    long user = userId("sites@example.test");
    long cargem = dealershipId("CARGEM");
    long other = createDealership("OTHER");
    long otherSite = insertSite(other, "X1", null, null, null);
    long beckton = siteId("CARGEM", "BECKTON");

    // No membership yet: refused.
    assertThatThrownBy(() -> insertUserSite(user, cargem, beckton, false))
        .isInstanceOf(DataIntegrityViolationException.class);

    insertMembership(user, cargem, "ACTIVE");
    insertUserSite(user, cargem, beckton, true);

    // Another dealership's site, under either dealership id: refused.
    assertThatThrownBy(() -> insertUserSite(user, cargem, otherSite, false))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> insertUserSite(user, other, otherSite, false))
        .isInstanceOf(DataIntegrityViolationException.class);

    // Same site twice, or a second primary site: refused.
    assertThatThrownBy(() -> insertUserSite(user, cargem, beckton, false))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> insertUserSite(user, cargem, siteId("CARGEM", "THAMES"), true))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  // ---- platform authority ---------------------------------------------------------------------

  @Test
  @DisplayName("the platform catalogue holds exactly the nine approved codes (MD-08, TQ-22, MD-12)")
  void platformCatalogueIsTheApprovedSet() {
    assertThat(
            jdbc.queryForList("SELECT code FROM platform_permissions ORDER BY code", String.class))
        .containsExactly(
            "platform.admin.manage",
            "platform.audit.view",
            "platform.dealership.create",
            "platform.dealership.manage",
            "platform.roles.manage",
            "platform.settings.manage",
            "platform.support_access.grant",
            "platform.support_access.revoke",
            "platform.support_access.use");
  }

  @Test
  @DisplayName("no user holds platform authority after start-up, the bootstrap admin included")
  void noUnintendedPlatformAuthority() {
    userId("someone@example.test");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM platform_permission_assignments", Integer.class))
        .isZero();
  }

  @Test
  @DisplayName("the dealership catalogue cannot hold a platform code, so no role can carry one")
  void dealershipRolesCannotAcquirePlatformPermissions() {
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM permissions WHERE code LIKE 'platform.%'", Integer.class))
        .isZero();
    assertThatThrownBy(
            () ->
                jdbc.update(
                    "INSERT INTO permissions (code, module, description)"
                        + " VALUES ('platform.dealership', 'platform', 'x')"))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(
            () ->
                jdbc.update(
                    "INSERT INTO permissions (code, module, description)"
                        + " VALUES ('platform.dealership.create', 'platform', 'x')"))
        .isInstanceOf(DataIntegrityViolationException.class);
    // role_permissions references permissions(id) only; no role reaches a platform code.
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM role_permissions rp JOIN permissions p"
                    + " ON p.id = rp.permission_id WHERE p.code LIKE 'platform.%'",
                Integer.class))
        .isZero();
  }

  @Test
  @DisplayName("platform assignments: named, reasoned, never to oneself, one active per code")
  void platformAssignmentConstraints() {
    long admin = userId("platform.a@example.test");
    long other = userId("platform.b@example.test");

    assertThatThrownBy(() -> assign(admin, "platform.admin.manage", admin, "self"))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> assign(other, "platform.admin.manage", admin, " "))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> assign(other, "platform.everything", admin, "unknown"))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> assign(other, "users.manage", admin, "dealership code"))
        .isInstanceOf(DataIntegrityViolationException.class);

    assign(other, "platform.audit.view", admin, "approved");
    assertThatThrownBy(() -> assign(other, "platform.audit.view", admin, "again"))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  @DisplayName("support grants are read-only, reasoned, bounded to 8 hours and never to oneself")
  void supportGrantConstraints() {
    long grantor = userId("grantor@example.test");
    long grantee = userId("grantee@example.test");
    long cargem = dealershipId("CARGEM");

    assertThatThrownBy(() -> grant(grantee, cargem, "READ_ONLY", "r", "1 hour", grantee))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> grant(grantee, cargem, "READ_WRITE", "r", "1 hour", grantor))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> grant(grantee, cargem, "READ_ONLY", " ", "1 hour", grantor))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> grant(grantee, cargem, "READ_ONLY", "r", "9 hours", grantor))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> grant(grantee, cargem, "READ_ONLY", "r", "0 seconds", grantor))
        .isInstanceOf(DataIntegrityViolationException.class);

    grant(grantee, cargem, "READ_ONLY", "ticket 42", "60 minutes", grantor);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM dealership_access_grants", Integer.class))
        .isEqualTo(1);
  }

  // ---- helpers --------------------------------------------------------------------------------

  private long userId(String email) {
    // These tests exercise the membership table itself, so the user starts with none.
    return users.createActiveWithoutMembership(email).getId();
  }

  private long dealershipId(String code) {
    return jdbc.queryForObject("SELECT id FROM dealerships WHERE code = ?", Long.class, code);
  }

  private long siteId(String dealership, String code) {
    return jdbc.queryForObject(
        "SELECT s.id FROM sites s JOIN dealerships d ON d.id = s.dealership_id"
            + " WHERE d.code = ? AND s.code = ?",
        Long.class,
        dealership,
        code);
  }

  private long createDealership(String code) {
    return jdbc.queryForObject(
        "INSERT INTO dealerships (code, name) VALUES (?, ?) RETURNING id", Long.class, code, code);
  }

  private long insertSite(long dealership, String code, String lat, String lng, Integer radius) {
    return jdbc.queryForObject(
        "INSERT INTO sites (dealership_id, code, name, geo_lat, geo_lng, geo_radius_m)"
            + " VALUES (?, ?, ?, ?::numeric, ?::numeric, ?) RETURNING id",
        Long.class,
        dealership,
        code,
        code,
        lat,
        lng,
        radius);
  }

  private void insertMembership(long user, long dealership, String status) {
    jdbc.update(
        "INSERT INTO dealership_memberships (user_id, dealership_id, status, site_scope)"
            + " VALUES (?, ?, ?, 'LISTED')",
        user,
        dealership,
        status);
  }

  private void insertUserSite(long user, long dealership, long site, boolean primary) {
    jdbc.update(
        "INSERT INTO user_sites (user_id, dealership_id, site_id, is_primary) VALUES (?, ?, ?, ?)",
        user,
        dealership,
        site,
        primary);
  }

  private void assign(long user, String code, long by, String reason) {
    jdbc.update(
        "INSERT INTO platform_permission_assignments (user_id, permission_code, reason, granted_by)"
            + " VALUES (?, ?, ?, ?)",
        user,
        code,
        reason,
        by);
  }

  private void grant(
      long grantee, long dealership, String scope, String reason, String window, long by) {
    jdbc.update(
        "INSERT INTO dealership_access_grants"
            + " (grantee_user_id, dealership_id, scope, reason, expires_at, granted_by)"
            + " VALUES (?, ?, ?, ?, now() + ?::interval, ?)",
        grantee,
        dealership,
        scope,
        reason,
        window,
        by);
  }
}
