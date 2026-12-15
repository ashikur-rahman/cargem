package com.cargem.identity.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.identity.api.AuthDtos;
import com.cargem.identity.internal.domain.LoginAttempt;
import com.cargem.identity.internal.domain.UserAccount;
import com.cargem.identity.internal.repo.LoginAttemptRepository;
import com.cargem.identity.internal.repo.MembershipRepository;
import com.cargem.identity.internal.repo.RoleRepository;
import com.cargem.identity.internal.repo.UserAccountRepository;
import com.cargem.identity.internal.security.CargemPrincipal;
import com.cargem.identity.internal.security.PrincipalFactory;
import com.cargem.identity.internal.security.RestrictionPolicy;
import com.cargem.identity.internal.security.Totp;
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
  private final MembershipRepository memberships;
  private final PrincipalFactory principals;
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
      MembershipRepository memberships,
      PrincipalFactory principals,
      LoginAttemptRepository attempts,
      PasswordEncoder encoder,
      AuditPort audit,
      CargemProperties properties,
      Clock clock) {
    this.users = users;
    this.roles = roles;
    this.memberships = memberships;
    this.principals = principals;
    this.attempts = attempts;
    this.encoder = encoder;
    this.audit = audit;
    this.properties = properties;
    this.clock = clock;
    this.dummyHash = encoder.encode("not-a-real-password-placeholder");
  }

  /**
   * Verifies credentials and, when enrolled, the second factor.
   *
   * <p>A refusal commits what it recorded (the failure count, the attempt row and the audit row)
   * before the exception reaches the caller. Rolling them back with the refusal disabled the
   * lockout and hid every refused sign-in from the audit trail (D-015).
   *
   * @throws DomainException with {@code INVALID_CREDENTIALS} for every refusal
   */
  @Transactional(noRollbackFor = DomainException.class)
  public AuthenticatedUser authenticate(
      String rawIdentifier, String rawPassword, String totpCode, String ip, String ua) {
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

    // The second factor is only evaluated when the password is right: an attacker with the wrong
    // password learns nothing, and a valid code cannot be burned by guessing passwords.
    boolean enrolled = user.isTotpEnrolled();
    boolean codeSupplied = totpCode != null && !totpCode.isBlank();
    long matchedStep = -1;
    boolean codeValid = false;
    boolean replayed = false;
    if (passwordOk && enrolled && codeSupplied) {
      matchedStep = Totp.matchStep(user.getTotpSecret(), totpCode, now.getEpochSecond());
      codeValid = matchedStep >= 0;
      replayed =
          codeValid && user.getTotpLastStep() != null && matchedStep <= user.getTotpLastStep();
    }

    LoginPolicy.Decision decision =
        LoginPolicy.decide(
            new LoginPolicy.Facts(
                passwordOk,
                user.isPasswordExpired(now),
                user.getStatus().canAuthenticate(),
                user.isMustChangePassword(),
                enrolled,
                user.isTotpRequired(),
                codeSupplied,
                codeValid,
                replayed,
                memberships
                    .findLive(user.getId())
                    .map(MembershipRepository.LiveMembership::admits)
                    .orElse(false)));

    if (decision.outcome() == LoginPolicy.Outcome.INVALID) {
      // Every refusal counts toward the lockout. Counting only bad passwords would let an attacker
      // hold a valid password and grind the six-digit space without ever tripping the lock.
      user.registerFailedLogin(
          properties.security().login().maxFailures(),
          now,
          properties.security().login().lockoutMinutes());
      users.save(user);
      recordAttempt(identifier, user.getId(), ip, ua, false, decision.auditReason(), now);
      audit.record(
          AuditAction.AUTH_LOGIN_FAILED, "USER", user.getId(), null, decision.auditReason(), null);
      if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
        audit.record(
            AuditAction.LOGIN_LOCKED, "USER", user.getId(), null, "lockout threshold", null);
      }
      throw new DomainException(ErrorCode.INVALID_CREDENTIALS);
    }

    user.registerSuccessfulLogin(now, ip);
    if (matchedStep >= 0) {
      // Replay protection: this time step can never authenticate a second time.
      user.recordTotpStep(matchedStep, now);
    }
    users.save(user);
    recordAttempt(identifier, user.getId(), ip, ua, true, null, now);
    audit.recordForActor(
        user.getId(),
        user.getUsername(),
        AuditAction.AUTH_LOGIN_SUCCEEDED,
        "USER",
        user.getId(),
        decision.outcome() == LoginPolicy.Outcome.SUCCESS
            ? null
            : "restricted: " + decision.outcome().name());

    return new AuthenticatedUser(
        toPrincipal(user, restrictionFor(decision.outcome())), user.getLastLoginAt());
  }

  private static String restrictionFor(LoginPolicy.Outcome outcome) {
    return switch (outcome) {
      case MUST_CHANGE_PASSWORD -> RestrictionPolicy.MUST_CHANGE_PASSWORD;
      case MUST_ENROL_TOTP -> RestrictionPolicy.MUST_ENROL_TOTP;
      default -> null;
    };
  }

  @Transactional(readOnly = true)
  public AuthDtos.MeResponse describeCurrentUser(CargemPrincipal principal, Instant sessionExpiry) {
    var roleCodes =
        roles.findRolesForUser(principal.userId(), principal.dealershipId()).stream()
            .map(r -> r.getCode())
            .sorted()
            .toList();
    return new AuthDtos.MeResponse(
        new AuthDtos.UserSummary(
            principal.userId(),
            principal.publicId(),
            principal.username(),
            principal.email(),
            principal.firstName(),
            principal.lastName(),
            principal.status(),
            RestrictionPolicy.MUST_CHANGE_PASSWORD.equals(principal.restriction())),
        roleCodes,
        principal.sortedPermissions(),
        principal.restriction(),
        null,
        sessionExpiry);
  }

  /**
   * The session's principal rebuilt from the stored user, after the user changed their own data.
   */
  public CargemPrincipal refreshed(UserAccount user, CargemPrincipal current) {
    return principals.build(user, current.restriction());
  }

  private CargemPrincipal toPrincipal(UserAccount user, String restriction) {
    return principals.build(user, restriction);
  }

  private void recordAttempt(
      String identifier,
      Long userId,
      String ip,
      String ua,
      boolean success,
      String reason,
      Instant now) {
    attempts.save(
        new LoginAttempt(
            identifier, userId, ip == null ? "0.0.0.0" : ip, ua, success, reason, now));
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
