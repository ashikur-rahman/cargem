package com.cargem.identity.internal.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * TOTP against the published HOTP vectors.
 *
 * <p>RFC 4226 Appendix D publishes the first ten 6-digit codes for the ASCII secret {@code
 * "12345678901234567890"}. TOTP is HOTP with the time step as the counter, so those vectors are
 * exactly the right fixture: they test the HMAC, the dynamic truncation and the modulus, which is
 * everything that can silently be wrong.
 */
class TotpTest {

  /** Base32 of the ASCII string "12345678901234567890" — the RFC 4226 test key. */
  private static final String RFC_SECRET = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";

  @Test
  @DisplayName("reproduces the RFC 4226 HOTP vectors for counters 0-9")
  void rfc4226Vectors() {
    String[] expected = {
      "755224", "287082", "359152", "969429", "338314",
      "254676", "287922", "162583", "399871", "520489"
    };
    for (int step = 0; step < expected.length; step++) {
      assertThat(Totp.codeAt(RFC_SECRET, step)).as("step %d", step).isEqualTo(expected[step]);
    }
  }

  @Test
  @DisplayName("the RFC secret decodes to the 20 bytes the vectors were computed from")
  void rfcSecretShape() {
    assertThat(Totp.base32Decode(RFC_SECRET))
        .isEqualTo("12345678901234567890".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
  }

  @Test
  @DisplayName("a generated secret is 160 bits of Base32 that round-trips")
  void generatedSecretRoundTrips() {
    String secret = Totp.generateSecret();
    assertThat(secret).hasSize(32).matches("[A-Z2-7]+");
    assertThat(Totp.base32Decode(secret)).hasSize(20);
    assertThat(Totp.codeAt(secret, 12345)).matches("\\d{6}");
  }

  @Test
  @DisplayName("two generated secrets differ")
  void secretsAreRandom() {
    assertThat(Totp.generateSecret()).isNotEqualTo(Totp.generateSecret());
  }

  @Test
  @DisplayName("accepts the current step and one either side, rejects the rest")
  void acceptsOneStepOfDrift() {
    long now = 1_700_000_000L;
    long step = Totp.stepAt(now);

    assertThat(Totp.matchStep(RFC_SECRET, Totp.codeAt(RFC_SECRET, step), now)).isEqualTo(step);
    assertThat(Totp.matchStep(RFC_SECRET, Totp.codeAt(RFC_SECRET, step - 1), now))
        .isEqualTo(step - 1);
    assertThat(Totp.matchStep(RFC_SECRET, Totp.codeAt(RFC_SECRET, step + 1), now))
        .isEqualTo(step + 1);

    assertThat(Totp.matchStep(RFC_SECRET, Totp.codeAt(RFC_SECRET, step - 2), now)).isEqualTo(-1);
    assertThat(Totp.matchStep(RFC_SECRET, Totp.codeAt(RFC_SECRET, step + 2), now)).isEqualTo(-1);
  }

  @Test
  @DisplayName("rejects malformed input rather than guessing")
  void rejectsMalformedCodes() {
    long now = 1_700_000_000L;
    assertThat(Totp.matchStep(RFC_SECRET, null, now)).isEqualTo(-1);
    assertThat(Totp.matchStep(RFC_SECRET, "", now)).isEqualTo(-1);
    assertThat(Totp.matchStep(RFC_SECRET, "abcdef", now)).isEqualTo(-1);
    assertThat(Totp.matchStep(RFC_SECRET, "12345", now)).isEqualTo(-1);
    assertThat(Totp.matchStep(RFC_SECRET, "1234567", now)).isEqualTo(-1);
    assertThat(Totp.matchStep(null, "123456", now)).isEqualTo(-1);
  }

  @Test
  @DisplayName("tolerates a space in the code, because people paste them formatted")
  void toleratesWhitespace() {
    long now = 1_700_000_000L;
    String code = Totp.codeAt(RFC_SECRET, Totp.stepAt(now));
    assertThat(Totp.matchStep(RFC_SECRET, " " + code + " ", now)).isGreaterThanOrEqualTo(0);
  }

  @Test
  @DisplayName("the provisioning URI carries the secret, issuer and standard parameters")
  void provisioningUri() {
    String uri = Totp.provisioningUri("Cargem", "j.smith", RFC_SECRET);
    assertThat(uri)
        .startsWith("otpauth://totp/Cargem:j.smith?secret=" + RFC_SECRET)
        .contains("issuer=Cargem")
        .contains("algorithm=SHA1")
        .contains("digits=6")
        .contains("period=30");
  }

  @Test
  @DisplayName("the step advances exactly every 30 seconds")
  void stepBoundaries() {
    assertThat(Totp.stepAt(0)).isZero();
    assertThat(Totp.stepAt(29)).isZero();
    assertThat(Totp.stepAt(30)).isEqualTo(1);
    assertThat(Totp.stepAt(59)).isEqualTo(1);
    assertThat(Totp.stepAt(60)).isEqualTo(2);
  }
}
