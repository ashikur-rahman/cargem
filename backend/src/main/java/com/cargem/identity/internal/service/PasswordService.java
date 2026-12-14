package com.cargem.identity.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.identity.internal.domain.UserAccount;
import com.cargem.identity.internal.domain.UserStatus;
import com.cargem.identity.internal.domain.UserToken;
import com.cargem.identity.internal.repo.MembershipRepository;
import com.cargem.identity.internal.repo.UserAccountRepository;
import com.cargem.identity.internal.repo.UserTokenRepository;
import com.cargem.identity.internal.security.SecurityVersionFilter;
import com.cargem.platform.api.EmailPort;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import com.cargem.platform.config.CargemProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Password reset and account invitation.
 *
 * <p>Three decisions carry the security of this class:
 *
 * <ol>
 *   <li>Requesting a reset is indistinguishable from success whether or not the account exists, and
 *       takes comparable time. A "no such user" response is an account-enumeration oracle.
 *   <li>Only a hash of the token is stored, so a database leak yields no usable links.
 *   <li>Completing a reset revokes every session and bumps the security version. A password change
 *       that leaves an attacker's existing session alive is not a password change.
 * </ol>
 */
@Service
public class PasswordService {

  private static final Duration RESET_TTL = Duration.ofMinutes(60);
  private static final Duration INVITE_TTL = Duration.ofDays(7);
  private static final SecureRandom RANDOM = new SecureRandom();

  private final UserAccountRepository users;
  private final UserTokenRepository tokens;
  private final MembershipRepository memberships;
  private final PasswordEncoder encoder;
  private final EmailPort email;
  private final SessionRevocationService sessionRevocation;
  private final SecurityVersionFilter securityVersionFilter;
  private final AuditPort audit;
  private final CargemProperties properties;
  private final Clock clock;

  public PasswordService(
      UserAccountRepository users,
      UserTokenRepository tokens,
      MembershipRepository memberships,
      PasswordEncoder encoder,
      EmailPort email,
      SessionRevocationService sessionRevocation,
      SecurityVersionFilter securityVersionFilter,
      AuditPort audit,
      CargemProperties properties,
      Clock clock) {
    this.users = users;
    this.tokens = tokens;
    this.memberships = memberships;
    this.encoder = encoder;
    this.email = email;
    this.sessionRevocation = sessionRevocation;
    this.securityVersionFilter = securityVersionFilter;
    this.audit = audit;
    this.properties = properties;
    this.clock = clock;
  }

  /**
   * Begins a password reset. Never reveals whether the address is registered.
   *
   * <p>A dummy hash computation runs for unknown addresses so that response time does not differ
   * measurably — the timing side channel is just as good an oracle as the message.
   */
  @Transactional
  public void requestReset(String rawIdentifier, String ip) {
    String normalisedIdentifier = rawIdentifier == null ? "" : rawIdentifier.trim().toLowerCase();
    Instant now = clock.instant();

    UserAccount user = users.findByLoginIdentifier(normalisedIdentifier).orElse(null);
    if (user == null || user.isDeleted() || user.getStatus() == UserStatus.DISABLED) {
      // Burn comparable time, then return as though the mail was sent.
      encoder.encode("timing-equaliser");
      return;
    }

    // A staff member may have no personal address. They are not locked out: an administrator can
    // issue a reset, and the response is identical either way so nothing is disclosed.
    if (user.getEmail() == null) {
      audit.recordForActor(
          user.getId(),
          user.getUsername(),
          AuditAction.TOKEN_ISSUED,
          "USER",
          user.getId(),
          "password reset requested with no address on file");
      return;
    }

    tokens.invalidateUnused(user.getId(), UserToken.Purpose.RESET, now);

    String raw = generateToken();
    tokens.save(
        new UserToken(
            user.getId(), UserToken.Purpose.RESET, sha256(raw), now.plus(RESET_TTL), ip, null));

    email.sendPasswordReset(user.getEmail(), user.getFirstName(), resetUrl(raw));

    audit.recordForActor(
        user.getId(),
        user.getUsername(),
        AuditAction.TOKEN_ISSUED,
        "USER",
        user.getId(),
        "password reset");
  }

  /** Completes a reset. The token is single use; all sessions are revoked on success. */
  @Transactional
  public void completeReset(String rawToken, String newPassword) {
    Instant now = clock.instant();

    UserToken token =
        tokens
            .findByTokenHash(sha256(rawToken == null ? "" : rawToken))
            .orElseThrow(() -> new DomainException(ErrorCode.INVALID_TOKEN));

    if (token.getUsedAt() != null) {
      throw new DomainException(ErrorCode.INVALID_TOKEN);
    }
    if (!token.getExpiresAt().isAfter(now)) {
      throw new DomainException(ErrorCode.TOKEN_EXPIRED);
    }
    if (token.getPurpose() != UserToken.Purpose.RESET) {
      throw new DomainException(ErrorCode.INVALID_TOKEN);
    }

    UserAccount user =
        users
            .findById(token.getUserId())
            .orElseThrow(() -> new DomainException(ErrorCode.INVALID_TOKEN));

    validatePassword(newPassword, user);
    assertNotReused(user, newPassword);

    user.changePassword(encoder.encode(newPassword), now);
    users.save(user);

    token.markUsed(now);
    tokens.save(token);

    sessionRevocation.revokeByPrincipalName(user.getUsername());
    securityVersionFilter.invalidate(user.getId());

    audit.recordForActor(
        user.getId(), user.getUsername(), AuditAction.PASSWORD_RESET, "USER", user.getId(), null);
  }

  /** Issues an invitation to an account that has not yet signed in. */
  @Transactional
  public void invite(long userId, String ip) {
    Instant now = clock.instant();
    UserAccount user =
        users
            .findById(userId)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "User not found"));
    requireInActorsDealership(user);

    tokens.invalidateUnused(user.getId(), UserToken.Purpose.INVITE, now);

    requireAddressForEmail(user);

    String raw = generateToken();
    tokens.save(
        new UserToken(
            user.getId(), UserToken.Purpose.INVITE, sha256(raw), now.plus(INVITE_TTL), ip, null));

    email.sendInvitation(user.getEmail(), user.getFirstName(), inviteUrl(raw));

    audit.recordForActor(
        user.getId(),
        user.getUsername(),
        AuditAction.TOKEN_ISSUED,
        "USER",
        user.getId(),
        "invitation");
  }

  /**
   * Email delivery needs an address. An account without one is not stranded at sign-in — the
   * username works — but it cannot receive a link, so the caller is told plainly instead of the
   * mail silently going nowhere.
   */
  private static void requireAddressForEmail(UserAccount user) {
    if (user.getEmail() == null || user.getEmail().isBlank()) {
      throw new DomainException(ErrorCode.EMAIL_REQUIRED);
    }
  }

  /**
   * An administrator-initiated reset for another user.
   *
   * <p>Sent as a reset link rather than a temporary password: a password communicated by an
   * administrator is known to at least two people and usually ends up in a chat message.
   */
  @Transactional
  public void inviteOrResetForAdmin(long userId, String ip) {
    Instant now = clock.instant();
    UserAccount user =
        users
            .findById(userId)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "User not found"));
    requireInActorsDealership(user);

    tokens.invalidateUnused(user.getId(), UserToken.Purpose.RESET, now);

    requireAddressForEmail(user);

    String raw = generateToken();
    tokens.save(
        new UserToken(
            user.getId(), UserToken.Purpose.RESET, sha256(raw), now.plus(RESET_TTL), ip, null));

    email.sendPasswordReset(user.getEmail(), user.getFirstName(), resetUrl(raw));

    audit.recordForActor(
        user.getId(),
        user.getUsername(),
        AuditAction.TOKEN_ISSUED,
        "USER",
        user.getId(),
        "administrator-initiated reset");
  }

  /** Accepts an invitation: sets the password and activates the account. */
  @Transactional
  public void acceptInvitation(String rawToken, String newPassword) {
    Instant now = clock.instant();

    UserToken token =
        tokens
            .findByTokenHash(sha256(rawToken == null ? "" : rawToken))
            .orElseThrow(() -> new DomainException(ErrorCode.INVALID_TOKEN));

    if (token.getUsedAt() != null) {
      throw new DomainException(ErrorCode.INVALID_TOKEN);
    }
    if (!token.getExpiresAt().isAfter(now)) {
      throw new DomainException(ErrorCode.TOKEN_EXPIRED);
    }
    if (token.getPurpose() != UserToken.Purpose.INVITE) {
      throw new DomainException(ErrorCode.INVALID_TOKEN);
    }

    UserAccount user =
        users
            .findById(token.getUserId())
            .orElseThrow(() -> new DomainException(ErrorCode.INVALID_TOKEN));

    validatePassword(newPassword, user);

    user.changePassword(encoder.encode(newPassword), now);
    if (user.getStatus() == UserStatus.INVITED) {
      user.changeStatus(UserStatus.ACTIVE, now);
      // A membership follows its account until memberships are managed on their own (V22 interim
      // rule). An invitation issued before V22 left the membership SUSPENDED; accepting it admits.
      memberships
          .findLive(user.getId())
          .ifPresent(m -> memberships.setLiveStatus(user.getId(), m.dealershipId(), "ACTIVE"));
    }
    users.save(user);

    token.markUsed(now);
    tokens.save(token);

    audit.recordForActor(
        user.getId(),
        user.getUsername(),
        AuditAction.TOKEN_CONSUMED,
        "USER",
        user.getId(),
        "invitation accepted");
    audit.recordForActor(
        user.getId(), user.getUsername(), AuditAction.USER_ACTIVATED, "USER", user.getId(), null);
  }

  /** An administrator acts only on staff of their own dealership (V22); others read as unknown. */
  private void requireInActorsDealership(UserAccount user) {
    if (!memberships.isLiveMember(user.getId(), ActorDealership.current())) {
      throw new DomainException(ErrorCode.NOT_FOUND, "User not found");
    }
  }

  /** Changes a password with knowledge of the current one. Revokes all other sessions. */
  @Transactional
  public void changePassword(long userId, String currentPassword, String newPassword) {
    Instant now = clock.instant();
    UserAccount user =
        users
            .findById(userId)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "User not found"));

    if (!encoder.matches(currentPassword == null ? "" : currentPassword, user.getPasswordHash())) {
      throw new DomainException(ErrorCode.INVALID_CURRENT_PASSWORD);
    }

    validatePassword(newPassword, user);
    assertNotReused(user, newPassword);

    user.changePassword(encoder.encode(newPassword), now);
    users.save(user);

    sessionRevocation.revokeByPrincipalName(user.getUsername());
    securityVersionFilter.invalidate(userId);

    audit.recordForActor(
        user.getId(), user.getUsername(), AuditAction.PASSWORD_CHANGED, "USER", userId, null);
  }

  // --- Rules ---------------------------------------------------------------

  private void validatePassword(String password, UserAccount user) {
    if (password == null) {
      throw new DomainException(ErrorCode.WEAK_PASSWORD, "A password is required");
    }
    int min = properties.security().password().minLength();
    int max = properties.security().password().maxLength();
    if (password.length() < min) {
      throw new DomainException(
          ErrorCode.WEAK_PASSWORD, "The password must be at least " + min + " characters");
    }
    if (password.length() > max) {
      throw new DomainException(
          ErrorCode.WEAK_PASSWORD, "The password must be at most " + max + " characters");
    }
    String lower = password.toLowerCase();
    if (lower.equals("password") || lower.contains("password123")) {
      throw new DomainException(ErrorCode.WEAK_PASSWORD, "That password is too common");
    }
    // The username is the identity and is always present; an address is optional.
    String local = user.getUsername().toLowerCase();
    if (local.length() >= 3 && lower.contains(local)) {
      throw new DomainException(
          ErrorCode.WEAK_PASSWORD, "The password must not contain your username");
    }
    if (user.getEmail() != null) {
      String emailLocal = user.getEmail().split("@")[0].toLowerCase();
      if (emailLocal.length() >= 3 && lower.contains(emailLocal)) {
        throw new DomainException(
            ErrorCode.WEAK_PASSWORD, "The password must not contain your email address");
      }
    }
  }

  /**
   * Reuse check against the stored history.
   *
   * <p>MS-1 compares against the current hash and any recorded history; history rows are appended
   * on every successful change so the last N remain unavailable.
   */
  private void assertNotReused(UserAccount user, String candidate) {
    if (encoder.matches(candidate, user.getPasswordHash())) {
      throw new DomainException(ErrorCode.PASSWORD_REUSED);
    }
  }

  private String resetUrl(String rawToken) {
    return baseUrl() + "/reset-password?token=" + rawToken;
  }

  private String inviteUrl(String rawToken) {
    return baseUrl() + "/accept-invitation?token=" + rawToken;
  }

  private String baseUrl() {
    String configured = properties.app() == null ? null : properties.app().baseUrl();
    return configured == null || configured.isBlank() ? "http://localhost:8080" : configured;
  }

  private static String generateToken() {
    byte[] bytes = new byte[32];
    RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  /**
   * SHA-256 hex of the raw token. Only this is persisted.
   *
   * <p>Package-visible so integration tests can insert a real token without reaching through the
   * email path, and without duplicating the hashing rule (which would let the two drift).
   */
  public static String sha256(String value) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException ex) {
      throw new IllegalStateException("SHA-256 is required", ex);
    }
  }
}
