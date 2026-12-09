package com.cargem.identity.internal.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Temporary-credential and second-factor rules on the account itself.
 *
 * <p>These assertions encode the three properties the client required of a temporary credential —
 * it expires, it is single-use, and it forces a change — plus the enrolment state machine that a
 * lost authenticator resets.
 */
class UserAccountRecoveryTest {

  private static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");

  private static UserAccount account() {
    UserAccount user = new UserAccount("j.smith", null, "hash-old", "John", "Smith");
    user.changeStatus(UserStatus.ACTIVE, NOW);
    return user;
  }

  @Test
  @DisplayName("a temporary password is single-use and forces a change")
  void temporaryPasswordIsSingleUse() {
    UserAccount user = account();
    user.issueTemporaryPassword("hash-temp", NOW.plusSeconds(3600), NOW);

    assertThat(user.isMustChangePassword()).isTrue();
    assertThat(user.getPasswordHash()).isEqualTo("hash-temp");
    assertThat(user.getPasswordExpiresAt()).isEqualTo(NOW.plusSeconds(3600));
  }

  @Test
  @DisplayName("a temporary password expires exactly at its deadline")
  void temporaryPasswordExpires() {
    UserAccount user = account();
    Instant expiresAt = NOW.plusSeconds(3600);
    user.issueTemporaryPassword("hash-temp", expiresAt, NOW);

    assertThat(user.isPasswordExpired(NOW)).isFalse();
    assertThat(user.isPasswordExpired(expiresAt.minusSeconds(1))).isFalse();
    assertThat(user.isPasswordExpired(expiresAt)).isTrue();
    assertThat(user.isPasswordExpired(expiresAt.plusSeconds(1))).isTrue();
  }

  @Test
  @DisplayName("an account with a normal password never counts as expired")
  void normalPasswordDoesNotExpire() {
    assertThat(account().isPasswordExpired(NOW.plusSeconds(86_400 * 365))).isFalse();
  }

  @Test
  @DisplayName("changing the password spends the temporary credential and clears its expiry")
  void changeSpendsTemporaryCredential() {
    UserAccount user = account();
    user.issueTemporaryPassword("hash-temp", NOW.plusSeconds(3600), NOW);
    long versionBefore = user.getSecurityVersion();

    user.changePassword("hash-new", NOW.plusSeconds(60));

    assertThat(user.isMustChangePassword()).isFalse();
    assertThat(user.getPasswordExpiresAt()).isNull();
    assertThat(user.isPasswordExpired(NOW.plusSeconds(7200))).isFalse();
    assertThat(user.getSecurityVersion()).isGreaterThan(versionBefore);
  }

  @Test
  @DisplayName("re-issuing replaces the previous credential, so two are never live at once")
  void reissueReplaces() {
    UserAccount user = account();
    user.issueTemporaryPassword("hash-first", NOW.plusSeconds(600), NOW);
    user.issueTemporaryPassword("hash-second", NOW.plusSeconds(3600), NOW);

    assertThat(user.getPasswordHash()).isEqualTo("hash-second");
    assertThat(user.getPasswordExpiresAt()).isEqualTo(NOW.plusSeconds(3600));
  }

  @Test
  @DisplayName(
      "issuing a credential clears a lockout, because the administrator has verified the person")
  void issuingClearsLockout() {
    UserAccount user = account();
    user.registerFailedLogin(1, NOW, 15);
    assertThat(user.isLocked(NOW)).isTrue();

    user.issueTemporaryPassword("hash-temp", NOW.plusSeconds(3600), NOW);

    assertThat(user.isLocked(NOW)).isFalse();
    assertThat(user.getFailedAttempts()).isZero();
  }

  @Test
  @DisplayName("enrolment is not trusted until a code confirms it")
  void enrolmentNeedsConfirmation() {
    UserAccount user = account();
    user.beginTotpEnrolment("JBSWY3DPEHPK3PXP", NOW);

    assertThat(user.getTotpSecret()).isEqualTo("JBSWY3DPEHPK3PXP");
    assertThat(user.isTotpEnrolled()).isFalse();

    user.confirmTotpEnrolment(58_000L, NOW);
    assertThat(user.isTotpEnrolled()).isTrue();
    assertThat(user.getTotpLastStep()).isEqualTo(58_000L);
  }

  @Test
  @DisplayName("an administrator reset removes the factor so the user must re-enrol")
  void resetRemovesFactor() {
    UserAccount user = account();
    user.beginTotpEnrolment("JBSWY3DPEHPK3PXP", NOW);
    user.confirmTotpEnrolment(58_000L, NOW);

    user.resetTotp(NOW.plusSeconds(60));

    assertThat(user.isTotpEnrolled()).isFalse();
    assertThat(user.getTotpSecret()).isNull();
    assertThat(user.getTotpEnrolledAt()).isNull();
    assertThat(user.getTotpLastStep()).isNull();
  }

  @Test
  @DisplayName(
      "security-relevant recovery actions bump the security version, killing stale sessions")
  void recoveryBumpsSecurityVersion() {
    UserAccount user = account();
    long start = user.getSecurityVersion();

    user.issueTemporaryPassword("hash-temp", NOW.plusSeconds(3600), NOW);
    long afterIssue = user.getSecurityVersion();
    user.beginTotpEnrolment("JBSWY3DPEHPK3PXP", NOW);
    user.confirmTotpEnrolment(1L, NOW);
    long afterEnrol = user.getSecurityVersion();
    user.resetTotp(NOW);

    assertThat(afterIssue).isGreaterThan(start);
    assertThat(afterEnrol).isGreaterThan(afterIssue);
    assertThat(user.getSecurityVersion()).isGreaterThan(afterEnrol);
  }

  @Test
  @DisplayName("the second factor is required by default on a new account")
  void totpRequiredByDefault() {
    assertThat(account().isTotpRequired()).isTrue();
  }
}
