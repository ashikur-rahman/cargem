package com.cargem.identity;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.identity.internal.service.PlatformBootstrapService;
import com.cargem.identity.internal.service.PlatformBootstrapService.Outcome;
import com.cargem.support.IntegrationTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** The one-time platform administrator bootstrap (TQ-20). */
@Tag("security")
class PlatformBootstrapTest extends IntegrationTestBase {

  @Autowired private PlatformBootstrapService bootstrap;

  @BeforeEach
  void noAssignments() {
    jdbc.update("DELETE FROM platform_permission_assignments");
  }

  @Test
  @DisplayName("not configured: nothing happens")
  void notConfigured() {
    assertThat(bootstrap.run("").outcome()).isEqualTo(Outcome.NOT_CONFIGURED);
    assertThat(bootstrap.run(null).outcome()).isEqualTo(Outcome.NOT_CONFIGURED);
    assertThat(assignments()).isZero();
  }

  @Test
  @DisplayName("one name is refused: nobody could ever join a single first holder")
  void oneNameIsTooFew() {
    users.createActive("gulam@example.test", "SYSTEM_ADMIN");
    assertThat(bootstrap.run("gulam").outcome()).isEqualTo(Outcome.TOO_FEW);
    assertThat(bootstrap.run("gulam, GULAM").outcome()).isEqualTo(Outcome.TOO_FEW);
    assertThat(assignments()).isZero();
  }

  @Test
  @DisplayName("all or nothing: a missing or suspended user means nobody is assigned")
  void allOrNothing() {
    users.createActive("gulam@example.test", "SYSTEM_ADMIN");
    var missing = bootstrap.run("gulam,ashikur");
    assertThat(missing.outcome()).isEqualTo(Outcome.USER_NOT_READY);
    assertThat(missing.usernames()).containsExactly("ashikur");

    long ashikur = users.createActive("ashikur@example.test", "SYSTEM_ADMIN").getId();
    jdbc.update(
        "UPDATE dealership_memberships SET status = 'SUSPENDED' WHERE user_id = ?", ashikur);
    assertThat(bootstrap.run("gulam,ashikur").outcome()).isEqualTo(Outcome.USER_NOT_READY);
    assertThat(assignments()).isZero();
  }

  @Test
  @DisplayName(
      "both ready: each gets platform.admin.manage and platform.roles.manage, audited, once")
  void assignsOnce() {
    long gulam = users.createActive("gulam@example.test", "SYSTEM_ADMIN").getId();
    long ashikur = users.createActive("ashikur@example.test", "SYSTEM_ADMIN").getId();
    long versionBefore = securityVersion(gulam);

    assertThat(bootstrap.run(" gulam , ashikur ").outcome()).isEqualTo(Outcome.ASSIGNED);

    assertThat(
            jdbc.queryForList(
                "SELECT user_id FROM platform_permission_assignments"
                    + " WHERE permission_code = 'platform.admin.manage' AND revoked_at IS NULL"
                    + " AND granted_by IS NULL ORDER BY user_id",
                Long.class))
        .containsExactly(gulam, ashikur);
    assertThat(assignments()).isEqualTo(4);
    assertThat(securityVersion(gulam)).isEqualTo(versionBefore + 1);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE action = 'PLATFORM_PERMISSION_ASSIGNED'"
                    + " AND dealership_id IS NULL AND actor_user_id IS NULL",
                Integer.class))
        .isEqualTo(4);
    assertThat(
            jdbc.queryForList(
                "SELECT user_id FROM platform_permission_assignments"
                    + " WHERE permission_code = 'platform.roles.manage' ORDER BY user_id",
                Long.class))
        .containsExactly(gulam, ashikur);

    // Once: a second start-up, even with the list changed, does nothing.
    users.createActive("third@example.test", "SYSTEM_ADMIN");
    assertThat(bootstrap.run("gulam,ashikur,third").outcome()).isEqualTo(Outcome.ALREADY_DONE);
    // Still once after a revocation: the bootstrap is not a way back in.
    jdbc.update(
        "UPDATE platform_permission_assignments SET revoked_at = now(), revoked_by = ?,"
            + " revoke_reason = 'test' WHERE user_id = ?",
        gulam,
        ashikur);
    assertThat(bootstrap.run("gulam,ashikur").outcome()).isEqualTo(Outcome.ALREADY_DONE);
    assertThat(assignments()).isEqualTo(4);
  }

  private int assignments() {
    return jdbc.queryForObject(
        "SELECT count(*) FROM platform_permission_assignments", Integer.class);
  }

  private long securityVersion(long userId) {
    return jdbc.queryForObject(
        "SELECT security_version FROM users WHERE id = ?", Long.class, userId);
  }
}
