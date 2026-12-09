package com.cargem.identity.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.identity.api.AuthDtos;
import com.cargem.identity.internal.domain.LoginAttempt;
import com.cargem.identity.internal.domain.UserAccount;
import com.cargem.identity.internal.repo.LoginAttemptRepository;
import com.cargem.identity.internal.repo.RoleRepository;
import com.cargem.identity.internal.repo.UserAccountRepository;
import com.cargem.identity.internal.security.CargemPrincipal;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import com.cargem.platform.config.CargemProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Authentication.
 *
 * <p>Failure is deliberately uniform: an unknown email, a wrong password and a disabled account all
 * return the same error and take a comparable amount of time (a dummy hash verification runs when
 * the user does not exist). This is what stops the login form being used to enumerate staff.
 */
@Service
public class AuthenticationService {

  private final UserAccountRepository users;
  private final RoleRepository roles;
  private final LoginAttemptRepository attempts;
  private final PasswordEncoder encoder;
  private final AuditPort audit;
  private final CargemProperties properties;
  private final Clock clock;

  /** Verified against for unknown users so that the timing is indistinguishable. */
  private final String dummyHash;

  public AuthenticationService(
      UserAccountRepository users,
      RoleRepository roles,
      LoginAttemptRepository attempts,
      PasswordEncoder encoder,
      AuditPort audit,
      CargemProperties properties,
      Clock clock) {
    this.users = users;
    this.roles = roles;
    this.attempts = attempts;
    this.encoder = encoder;
    this.audit = audit;
    this.properties = properties;
    this.clock = clock;
    this.dummyHash = encoder.encode("not-a-real-password-placeholder");
  }

  /**
   * Verifies credentials and returns the principal to place in the session.
   *
   * @throws DomainException with {@code INVALID_CREDENTIALS} for every failure mode
   */
  @Transactional
  public AuthenticatedUser authenticate(
      String rawIdentifier, String rawPassword, String ip, String ua) {
    Instant now = clock.instant();
    String identifier = rawIdentifier == null ? "" : rawIdentifier.trim().toLowerCase();

    UserAccount user = users.findByLoginIdentifier(identifier).orElse(null);

    if (user == null) {
      encoder.matches(rawPassword == null ? "" : rawPassword, dummyHash);
      recordAttempt(identifier, null, ip, ua, false, "NO_USER", now);
      audit.record(AuditAction.AUTH_LOGIN_FAILED, "USER", null, null, "unknown account", null);
      throw new DomainException(ErrorCode.INVALID_CREDENTIALS);
    }

    if (user.isLocked(now)) {
      recordAttempt(identifier, user.getId(), ip, ua, false, "LOCKED", now);
      audit.record(
          AuditAction.AUTH_LOGIN_FAILED, "USER", user.getId(), null, "account locked", null);
      // Deliberately the same code: the lock state is not disclosed to an unauthenticated caller.
      throw new DomainException(ErrorCode.INVALID_CREDENTIALS);
    }

    boolean passwordOk =
        encoder.matches(rawPassword == null ? "" : rawPassword, user.getPasswordHash());

    if (!passwordOk) {
      user.registerFailedLogin(
          properties.security().login().maxFailures(),
          now,
          properties.security().login().lockoutMinutes());
      users.save(user);
      recordAttempt(identifier, user.getId(), ip, ua, false, "BAD_PASSWORD", now);
      audit.record(AuditAction.AUTH_LOGIN_FAILED, "USER", user.getId(), null, "bad password", null);
      if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
        audit.record(
            AuditAction.LOGIN_LOCKED, "USER", user.getId(), null, "lockout threshold", null);
      }
      throw new DomainException(ErrorCode.INVALID_CREDENTIALS);
    }

    if (!user.getStatus().canAuthenticate()) {
      recordAttempt(identifier, user.getId(), ip, ua, false, "NOT_ACTIVE", now);
      audit.record(AuditAction.AUTH_LOGIN_FAILED, "USER", user.getId(), null, "not active", null);
      throw new DomainException(ErrorCode.INVALID_CREDENTIALS);
    }

    user.registerSuccessfulLogin(now, ip);
    users.save(user);
    recordAttempt(identifier, user.getId(), ip, ua, true, null, now);
    audit.recordForActor(
        user.getId(),
        user.getUsername(),
        AuditAction.AUTH_LOGIN_SUCCEEDED,
        "USER",
        user.getId(),
        null);

    return new AuthenticatedUser(toPrincipal(user), user.getLastLoginAt());
  }

  @Transactional(readOnly = true)
  public AuthDtos.MeResponse describeCurrentUser(CargemPrincipal principal, Instant sessionExpiry) {
    var roleCodes =
        roles.findRolesForUser(principal.userId()).stream().map(r -> r.getCode()).sorted().toList();
    return new AuthDtos.MeResponse(
        new AuthDtos.UserSummary(
            principal.userId(),
            principal.publicId(),
            principal.username(),
            principal.email(),
            principal.firstName(),
            principal.lastName(),
            principal.status(),
            false),
        roleCodes,
        principal.sortedPermissions(),
        null,
        sessionExpiry);
  }

  private CargemPrincipal toPrincipal(UserAccount user) {
    var permissionCodes = roles.findPermissionCodesForUser(user.getId());
    var roleCodes = roles.findRolesForUser(user.getId()).stream().map(r -> r.getCode()).toList();
    return new CargemPrincipal(
        user.getId(),
        user.getPublicId().toString(),
        user.getUsername(),
        user.getEmail(),
        user.getPasswordHash(),
        user.getFirstName(),
        user.getLastName(),
        user.getStatus().name(),
        user.getSecurityVersion(),
        new java.util.HashSet<>(permissionCodes));
  }

  private void recordAttempt(
      String email,
      Long userId,
      String ip,
      String ua,
      boolean success,
      String reason,
      Instant now) {
    attempts.save(
        new LoginAttempt(email, userId, ip == null ? "0.0.0.0" : ip, ua, success, reason, now));
  }

  /** The result of a successful authentication, before the session is established. */
  public record AuthenticatedUser(CargemPrincipal principal, Instant lastLoginAt) {
    public List<String> roles() {
      return principal.sortedPermissions();
    }
  }

  /** Session lifetime used when reporting expiry to the client. */
  public Duration idleTimeout() {
    return Duration.ofMinutes(properties.security().session().idleMinutes());
  }
}
