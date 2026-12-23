package com.cargem.identity.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.identity.api.AuthDtos;
import com.cargem.identity.internal.domain.UserAccount;
import com.cargem.identity.internal.repo.UserAccountRepository;
import com.cargem.identity.internal.security.SecurityVersionFilter;
import com.cargem.identity.internal.security.Totp;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import com.cargem.platform.config.CargemProperties;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Administrator-assisted account recovery.
 *
 * <p>Exists because an employee is never required to have an email address, so there is no
 * mail-based recovery path to fall back on. Every mechanism here is issued by an authorised
 * administrator, is single-use, expires, and is audited.
 *
 * <p>Nothing in this class returns, logs or audits a secret after it has been handed over. The
 * temporary password is in the HTTP response exactly once; a TOTP secret is returned once during
 * enrolment and never again.
 */
@Service
public class AccountRecoveryService {

  private final UserAccountRepository users;
  private final PasswordEncoder encoder;
  private final SessionRevocationService sessionRevocation;
  private final SecurityVersionFilter securityVersionFilter;
  private final AuditPort audit;
  private final CargemProperties properties;
  private final Clock clock;
  private final ActorDealership actorDealership;

  public AccountRecoveryService(
      UserAccountRepository users,
      PasswordEncoder encoder,
      SessionRevocationService sessionRevocation,
      SecurityVersionFilter securityVersionFilter,
      AuditPort audit,
      CargemProperties properties,
      Clock clock,
      ActorDealership actorDealership) {
    this.users = users;
    this.encoder = encoder;
    this.sessionRevocation = sessionRevocation;
    this.securityVersionFilter = securityVersionFilter;
    this.audit = audit;
    this.properties = properties;
    this.clock = clock;
    this.actorDealership = actorDealership;
  }

  /**
   * Issues a temporary credential: initial access for a new account, or the replacement for a
   * forgotten password.
   *
   * <p>The plaintext is returned to the administrator once and is deliberately <em>not</em> written
   * to the audit trail, which records only that a credential was issued and to whom.
   */
  @Transactional
  public AuthDtos.TemporaryPasswordResponse issueTemporaryPassword(long userId, String reason) {
    Instant now = clock.instant();
    UserAccount user = actorDealership.requireManageable(requireLiveUser(userId));

    String raw = generatePassword();
    Instant expiresAt =
        now.plusSeconds(properties.security().recovery().temporaryPasswordHours() * 3600L);

    user.issueTemporaryPassword(encoder.encode(raw), expiresAt, now);
    users.save(user);

    // Any session established with the previous credential must die: otherwise "single use" is a
    // property of the password rather than of the access.
    sessionRevocation.revokeByPrincipalName(user.getUsername());
    securityVersionFilter.invalidate(userId);

    audit.record(
        AuditAction.TEMPORARY_PASSWORD_ISSUED,
        "USER",
        userId,
        null,
        null,
        Map.of(
            "username", user.getUsername(),
            "reason", reason,
            "expiresAt", expiresAt.toString()));

    return new AuthDtos.TemporaryPasswordResponse(raw, expiresAt);
  }

  /**
   * Removes the second factor so the user can enrol a new device. The user is not trusted again
   * until they complete enrolment, which the restricted-session rule enforces at the next sign-in.
   */
  @Transactional
  public void resetTotp(long userId, String reason) {
    Instant now = clock.instant();
    UserAccount user = actorDealership.requireManageable(requireLiveUser(userId));

    if (!user.isTotpEnrolled()) {
      // Idempotent by design: an administrator acting on stale information should not have to guess
      // whether the reset already happened.
      audit.record(
          AuditAction.TOTP_RESET,
          "USER",
          userId,
          null,
          null,
          Map.of("username", user.getUsername(), "reason", reason, "alreadyUnenrolled", true));
      return;
    }

    user.resetTotp(now);
    users.save(user);
    sessionRevocation.revokeByPrincipalName(user.getUsername());
    securityVersionFilter.invalidate(userId);

    audit.record(
        AuditAction.TOTP_RESET,
        "USER",
        userId,
        null,
        null,
        Map.of("username", user.getUsername(), "reason", reason, "alreadyUnenrolled", false));
  }

  /** Starts enrolment. Refused when the user already has a confirmed authenticator. */
  @Transactional
  public AuthDtos.TotpEnrolmentResponse beginTotpEnrolment(long userId) {
    Instant now = clock.instant();
    UserAccount user = requireLiveUser(userId);

    if (user.isTotpEnrolled()) {
      throw new DomainException(
          ErrorCode.TOTP_ALREADY_ENROLLED,
          "A second factor is already enrolled. An administrator must reset it first.");
    }

    String secret = Totp.generateSecret();
    user.beginTotpEnrolment(secret, now);
    users.save(user);

    return new AuthDtos.TotpEnrolmentResponse(
        secret, Totp.provisioningUri("Cargem", user.getUsername(), secret));
  }

  /** Confirms enrolment by proving possession once. */
  @Transactional
  public void confirmTotpEnrolment(long userId, String code) {
    Instant now = clock.instant();
    UserAccount user = requireLiveUser(userId);

    if (user.getTotpSecret() == null) {
      throw new DomainException(ErrorCode.INVALID_TOTP, "Enrolment has not been started.");
    }

    long step = Totp.matchStep(user.getTotpSecret(), code, now.getEpochSecond());
    if (step < 0) {
      throw new DomainException(ErrorCode.INVALID_TOTP, "That code is not valid.");
    }

    user.confirmTotpEnrolment(step, now);
    users.save(user);

    audit.record(
        AuditAction.TOTP_ENROLLED,
        "USER",
        userId,
        null,
        null,
        Map.of("username", user.getUsername()));
  }

  /**
   * Generates a temporary password that satisfies the password policy on its own: URL-safe base64
   * of {@code temporaryPasswordBytes} random bytes is always longer than the 12-character minimum,
   * and contains no dictionary word to trip the blocklist.
   */
  private String generatePassword() {
    byte[] bytes = new byte[properties.security().recovery().temporaryPasswordBytes()];
    new SecureRandom().nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  private UserAccount requireLiveUser(long userId) {
    UserAccount user =
        users
            .findById(userId)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "User not found"));
    if (user.isDeleted()) {
      throw new DomainException(ErrorCode.NOT_FOUND, "User not found");
    }
    return user;
  }
}
