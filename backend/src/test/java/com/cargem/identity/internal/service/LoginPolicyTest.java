package com.cargem.identity.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.identity.internal.service.LoginPolicy.Decision;
import com.cargem.identity.internal.service.LoginPolicy.Facts;
import com.cargem.identity.internal.service.LoginPolicy.Outcome;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * The sign-in decision matrix, every branch.
 *
 * <p>These are security rules. A rule that can only be exercised through an HTTP call with a
 * database is a rule that will not be exercised, so the decision was extracted from the service to
 * be tested directly and exhaustively.
 */
class LoginPolicyTest {

  /** Everything true: a healthy, enrolled user with a valid current code. */
  private static Facts healthy() {
    return new Facts(true, false, true, false, true, true, true, true, false);
  }

  @Nested
  @DisplayName("credentials")
  class Credentials {

    @Test
    @DisplayName("a wrong password is refused before the account state is judged")
    void wrongPassword() {
      Decision decision =
          LoginPolicy.decide(new Facts(false, false, false, false, true, true, true, true, false));
      assertThat(decision.outcome()).isEqualTo(Outcome.INVALID);
      assertThat(decision.auditReason()).isEqualTo("BAD_PASSWORD");
    }

    @Test
    @DisplayName("a disabled account is refused even with the right password and code")
    void disabledAccount() {
      Decision decision =
          LoginPolicy.decide(new Facts(true, false, false, false, true, true, true, true, false));
      assertThat(decision.outcome()).isEqualTo(Outcome.INVALID);
      assertThat(decision.auditReason()).isEqualTo("NOT_ACTIVE");
    }

    @Test
    @DisplayName(
        "without an active membership of an active dealership, everything else right is refused")
    void noAdmittingMembership() {
      Decision decision =
          LoginPolicy.decide(
              new Facts(true, false, true, false, true, true, true, true, false, false));
      assertThat(decision.outcome()).isEqualTo(Outcome.INVALID);
      assertThat(decision.auditReason()).isEqualTo("NO_ACTIVE_MEMBERSHIP");
    }

    @Test
    @DisplayName("a wrong password is reported as such even when the membership is also missing")
    void passwordIsJudgedBeforeMembership() {
      // The membership must never be probe-able: without the password, it is not consulted.
      Decision decision =
          LoginPolicy.decide(
              new Facts(false, false, true, false, true, true, true, true, false, false));
      assertThat(decision.auditReason()).isEqualTo("BAD_PASSWORD");
    }

    @Test
    @DisplayName("an expired temporary credential is spent, even with the right password")
    void expiredTemporaryCredential() {
      Decision decision =
          LoginPolicy.decide(new Facts(true, true, true, true, false, true, false, false, false));
      assertThat(decision.outcome()).isEqualTo(Outcome.INVALID);
      assertThat(decision.auditReason()).isEqualTo("PASSWORD_EXPIRED");
    }
  }

  @Nested
  @DisplayName("second factor")
  class SecondFactor {

    @Test
    @DisplayName("an enrolled user with no code is refused")
    void missingCode() {
      Decision decision =
          LoginPolicy.decide(new Facts(true, false, true, false, true, true, false, false, false));
      assertThat(decision.outcome()).isEqualTo(Outcome.INVALID);
      assertThat(decision.auditReason()).isEqualTo("TOTP_MISSING");
    }

    @Test
    @DisplayName("an enrolled user with a wrong code is refused")
    void wrongCode() {
      Decision decision =
          LoginPolicy.decide(new Facts(true, false, true, false, true, true, true, false, false));
      assertThat(decision.outcome()).isEqualTo(Outcome.INVALID);
      assertThat(decision.auditReason()).isEqualTo("TOTP_INVALID");
    }

    @Test
    @DisplayName("a code already used inside its window is refused")
    void replayedCode() {
      Decision decision =
          LoginPolicy.decide(new Facts(true, false, true, false, true, true, true, true, true));
      assertThat(decision.outcome()).isEqualTo(Outcome.INVALID);
      assertThat(decision.auditReason()).isEqualTo("TOTP_REPLAY");
    }

    @Test
    @DisplayName("an enrolled user with a valid fresh code succeeds")
    void validCode() {
      assertThat(LoginPolicy.decide(healthy()).outcome()).isEqualTo(Outcome.SUCCESS);
    }

    @Test
    @DisplayName("an unenrolled user who must enrol gets a restricted session, not a refusal")
    void mustEnrol() {
      Decision decision =
          LoginPolicy.decide(new Facts(true, false, true, false, false, true, false, false, false));
      assertThat(decision.outcome()).isEqualTo(Outcome.MUST_ENROL_TOTP);
      assertThat(decision.auditReason()).isNull();
    }

    @Test
    @DisplayName("an unenrolled user when the factor is waived signs in normally")
    void waived() {
      Decision decision =
          LoginPolicy.decide(
              new Facts(true, false, true, false, false, false, false, false, false));
      assertThat(decision.outcome()).isEqualTo(Outcome.SUCCESS);
    }
  }

  @Nested
  @DisplayName("temporary password")
  class TemporaryPassword {

    @Test
    @DisplayName("a valid temporary password yields a session that can only change the password")
    void mustChangePassword() {
      Decision decision =
          LoginPolicy.decide(new Facts(true, false, true, true, false, true, false, false, false));
      assertThat(decision.outcome()).isEqualTo(Outcome.MUST_CHANGE_PASSWORD);
    }

    @Test
    @DisplayName(
        "changing the password takes priority over enrolment, so the user fixes one thing first")
    void passwordChangeBeforeEnrolment() {
      Decision decision =
          LoginPolicy.decide(new Facts(true, false, true, true, false, true, false, false, false));
      assertThat(decision.outcome()).isEqualTo(Outcome.MUST_CHANGE_PASSWORD);
    }

    @Test
    @DisplayName(
        "an enrolled user with a valid code but a temporary password still has to change it")
    void enrolledButTemporary() {
      Decision decision =
          LoginPolicy.decide(new Facts(true, false, true, true, true, true, true, true, false));
      assertThat(decision.outcome()).isEqualTo(Outcome.MUST_CHANGE_PASSWORD);
    }
  }
}
