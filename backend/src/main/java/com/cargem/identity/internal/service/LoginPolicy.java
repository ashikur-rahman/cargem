package com.cargem.identity.internal.service;

/**
 * The sign-in decision, isolated from the database so the whole matrix is unit-testable.
 *
 * <p>Every branch here is a security rule, and a rule that can only be exercised through an HTTP
 * call with a database is a rule that will not be exercised. The service gathers the facts; this
 * class decides; {@code LoginPolicyTest} asserts every combination.
 *
 * <p>Order is deliberate. Credentials are checked before the account state is disclosed, an expired
 * temporary password is refused before a second factor is considered, and a second factor is
 * checked before a restricted session is granted.
 */
public final class LoginPolicy {

  private LoginPolicy() {}

  /** What the caller may do after a successful credential check. */
  public enum Outcome {
    /** Full session. */
    SUCCESS,
    /** Restricted session: the temporary password must be replaced first. */
    MUST_CHANGE_PASSWORD,
    /** Restricted session: a second factor must be enrolled before anything else. */
    MUST_ENROL_TOTP,
    /** No session. The response is uniform; the reason is recorded for audit only. */
    INVALID
  }

  /** Everything the decision needs, gathered from the account and the request. */
  public record Facts(
      boolean passwordMatches,
      boolean passwordExpired,
      boolean canAuthenticate,
      boolean mustChangePassword,
      boolean totpEnrolled,
      boolean totpRequired,
      boolean totpCodeSupplied,
      boolean totpCodeValid,
      boolean totpCodeReplayed) {

    /** Convenience for the common case where no second factor exists. */
    public static Facts passwordOnly(boolean passwordMatches, boolean canAuthenticate) {
      return new Facts(
          passwordMatches, false, canAuthenticate, false, false, false, false, false, false);
    }
  }

  /** The outcome and, when it is a refusal, the audit reason. */
  public record Decision(Outcome outcome, String auditReason) {}

  public static Decision decide(Facts facts) {
    // 1. A wrong password is refused before anything about the account is revealed.
    if (!facts.passwordMatches()) {
      return invalid("BAD_PASSWORD");
    }

    // 2. A disabled or suspended account cannot authenticate even with a correct password.
    if (!facts.canAuthenticate()) {
      return invalid("NOT_ACTIVE");
    }

    // 3. A temporary credential that has expired is spent. The user needs a new one from an
    //    administrator; there is no path from here back to a usable password.
    if (facts.passwordExpired()) {
      return invalid("PASSWORD_EXPIRED");
    }

    // 4. A second factor, once enrolled, is mandatory. A missing, wrong or reused code is a refusal
    // —
    //    not a prompt — so an attacker holding only the password learns nothing from the response.
    if (facts.totpEnrolled()) {
      if (!facts.totpCodeSupplied()) {
        return invalid("TOTP_MISSING");
      }
      if (!facts.totpCodeValid()) {
        return invalid("TOTP_INVALID");
      }
      if (facts.totpCodeReplayed()) {
        return invalid("TOTP_REPLAY");
      }
    }

    // 5. A temporary password is usable exactly once, and only to replace itself.
    if (facts.mustChangePassword()) {
      return new Decision(Outcome.MUST_CHANGE_PASSWORD, null);
    }

    // 6. No second factor yet. The session exists only to enrol one.
    if (!facts.totpEnrolled() && facts.totpRequired()) {
      return new Decision(Outcome.MUST_ENROL_TOTP, null);
    }

    return new Decision(Outcome.SUCCESS, null);
  }

  private static Decision invalid(String reason) {
    return new Decision(Outcome.INVALID, reason);
  }
}
