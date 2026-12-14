package com.cargem.support;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.identity.internal.domain.UserAccount;
import com.cargem.identity.internal.domain.UserRole;
import com.cargem.identity.internal.domain.UserStatus;
import com.cargem.identity.internal.repo.RoleRepository;
import com.cargem.identity.internal.repo.UserAccountRepository;
import com.cargem.identity.internal.repo.UserRoleRepository;
import com.cargem.identity.internal.security.Totp;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates real users with real role assignments for integration tests.
 *
 * <p>Tests use the actual seeded roles rather than constructed authorities, so a change to the seed
 * migration that breaks the permission model fails the tests rather than passing them.
 */
@Component
public class TestUserFactory {

  public static final String PASSWORD = "test-password-123456";

  /** Enrolled secrets by email and username; one entry object shared by both keys. */
  private static final Map<String, TotpState> TOTP = new ConcurrentHashMap<>();

  private static final class TotpState {
    private final String secret;
    private long lastStep = Long.MIN_VALUE;

    private TotpState(String secret) {
      this.secret = secret;
    }
  }

  /**
   * A valid, never-reused code for a factory-enrolled user, or null for anyone else. The server
   * refuses a step at or below the last one accepted, so each login takes the next step inside the
   * accepted window of current-1 to current+1.
   */
  public static String nextTotpCode(String identifier) {
    TotpState state = TOTP.get(identifier.toLowerCase());
    if (state == null) {
      return null;
    }
    synchronized (state) {
      long step = Math.max(Totp.stepAt(Instant.now().getEpochSecond()), state.lastStep + 1);
      state.lastStep = step;
      return Totp.codeAt(state.secret, step);
    }
  }

  private final UserAccountRepository users;
  private final RoleRepository roles;
  private final UserRoleRepository userRoles;
  private final PasswordEncoder encoder;
  private final Clock clock;
  private final AuditPort audit;
  private final org.springframework.jdbc.core.JdbcTemplate jdbc;

  public TestUserFactory(
      UserAccountRepository users,
      RoleRepository roles,
      UserRoleRepository userRoles,
      PasswordEncoder encoder,
      Clock clock,
      AuditPort audit,
      org.springframework.jdbc.core.JdbcTemplate jdbc) {
    this.users = users;
    this.roles = roles;
    this.userRoles = userRoles;
    this.encoder = encoder;
    this.clock = clock;
    this.audit = audit;
    this.jdbc = jdbc;
  }

  /**
   * A fresh ACTIVE user holding exactly the named roles.
   *
   * <p>{@code REQUIRES_NEW} so the row is committed and visible to the request thread handling the
   * subsequent login. A plain {@code @Transactional} would roll back when the test method ends,
   * which is after the HTTP call has already looked for the user.
   */
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public UserAccount createActive(String email, String... roleCodes) {
    return createActiveIn(cargemId(), email, roleCodes);
  }

  /**
   * A fresh ACTIVE user with an ACTIVE membership of the given dealership, holding exactly the
   * named roles there (V22). Isolation tests use this to put a second dealership's staff in the
   * system.
   */
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public UserAccount createActiveIn(long dealershipId, String email, String... roleCodes) {
    // Tests identify users by address; derive the username from it, mirroring the V13 backfill.
    // ck_users_username_format requires at least three characters, so short local parts are padded.
    String local = email.split("@")[0].toLowerCase();
    String username = local.length() < 3 ? local + "-user" : local;
    UserAccount user = new UserAccount(username, email, encoder.encode(PASSWORD), "Test", "User");
    user.changeStatus(UserStatus.ACTIVE, clock.instant());
    // Enrol a real second factor so the user gets a full session, as every staff member must.
    String secret = Totp.generateSecret();
    Instant now = clock.instant();
    user.beginTotpEnrolment(secret, now);
    user.confirmTotpEnrolment(Totp.stepAt(now.getEpochSecond()) - 2, now);
    UserAccount saved = users.saveAndFlush(user);
    TOTP.put(email.toLowerCase(), new TotpState(secret));
    TOTP.put(username, TOTP.get(email.toLowerCase()));

    // Every user belongs to one dealership; roles are held there (V22). Written with SQL in the
    // same transaction, because no dealership is in scope on the test thread.
    jdbc.update(
        """
        INSERT INTO dealership_memberships (user_id, dealership_id, status, site_scope)
        VALUES (?, ?, 'ACTIVE', 'ALL')
        """,
        saved.getId(),
        dealershipId);
    for (String code : roleCodes) {
      var role =
          roles
              .findByCode(code)
              .orElseThrow(() -> new IllegalStateException("Role not seeded: " + code));
      userRoles.saveAndFlush(new UserRole(saved.getId(), dealershipId, role.getId(), null));
    }
    audit.record(AuditAction.USER_CREATED, "USER", saved.getId(), null, null, Map.of("test", true));
    return saved;
  }

  /**
   * A fresh ACTIVE user with no dealership membership and no role. Only for tests of the membership
   * table itself: since V22 every real user has a membership, and this user cannot sign in.
   */
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public UserAccount createActiveWithoutMembership(String email) {
    String local = email.split("@")[0].toLowerCase();
    String username = local.length() < 3 ? local + "-user" : local;
    UserAccount user = new UserAccount(username, email, encoder.encode(PASSWORD), "Test", "User");
    user.changeStatus(UserStatus.ACTIVE, clock.instant());
    return users.saveAndFlush(user);
  }

  public UserAccount createWithRole(String email, String roleCode) {
    return createActive(email, roleCode);
  }

  /** The seeded first dealership. */
  public long cargemId() {
    return jdbc.queryForObject("SELECT id FROM dealerships WHERE code = 'CARGEM'", Long.class);
  }

  /** Role codes held by a user, read from the database so a lack of roles.view cannot mask it. */
  public java.util.Set<String> findRolesForUserAsCodes(long userId) {
    return new java.util.HashSet<>(
        jdbc.queryForList(
            """
            SELECT r.code FROM roles r JOIN user_roles ur ON ur.role_id = r.id
            WHERE ur.user_id = ?
            """,
            String.class,
            userId));
  }

  /** Assigns a role in the user's own (live) dealership. */
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void assignRole(long userId, String roleCode) {
    var role = roles.findByCode(roleCode).orElseThrow();
    long dealershipId =
        jdbc.queryForObject(
            "SELECT dealership_id FROM dealership_memberships WHERE user_id = ? AND status <> 'ENDED'",
            Long.class,
            userId);
    userRoles.saveAndFlush(new UserRole(userId, dealershipId, role.getId(), null));
  }
}
