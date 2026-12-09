package com.cargem.identity.internal.security;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Time-based one-time passwords (RFC 6238 over RFC 4226 HMAC-SHA1).
 *
 * <p>Implemented directly rather than through a library: the algorithm is sixty lines of standard
 * code with published test vectors, and a dependency here would need an ADR for no benefit. It
 * produces the standard 6-digit, 30-second code that Google Authenticator, Authy, 1Password and
 * Microsoft Authenticator all accept.
 *
 * <p>Verification accepts one step either side of now, which absorbs clock drift without widening
 * the window enough to matter. Replay protection is the caller's job: the accepted step is recorded
 * so a code cannot be used twice inside its own window.
 */
public final class Totp {

  /** RFC 4226 recommends 160 bits of shared secret. */
  private static final int SECRET_BYTES = 20;

  private static final int DIGITS = 6;
  private static final int PERIOD_SECONDS = 30;

  private static final char[] BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".toCharArray();

  private Totp() {}

  /** A fresh Base32 secret. */
  public static String generateSecret() {
    byte[] bytes = new byte[SECRET_BYTES];
    new SecureRandom().nextBytes(bytes);
    return base32Encode(bytes);
  }

  /** The time step containing the given instant. */
  public static long stepAt(long epochSeconds) {
    return Math.floorDiv(epochSeconds, PERIOD_SECONDS);
  }

  /** The 6-digit code for one specific step. Exposed so tests can use the RFC vectors. */
  public static String codeAt(String base32Secret, long step) {
    try {
      Mac mac = Mac.getInstance("HmacSHA1");
      mac.init(new SecretKeySpec(base32Decode(base32Secret), "HmacSHA1"));
      byte[] hash = mac.doFinal(ByteBuffer.allocate(8).putLong(step).array());

      int offset = hash[hash.length - 1] & 0x0f;
      int binary =
          ((hash[offset] & 0x7f) << 24)
              | ((hash[offset + 1] & 0xff) << 16)
              | ((hash[offset + 2] & 0xff) << 8)
              | (hash[offset + 3] & 0xff);

      return String.format("%0" + DIGITS + "d", binary % 1_000_000);
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("HmacSHA1 is required by the JRE", e);
    }
  }

  /**
   * Checks a user-supplied code against the secret.
   *
   * @return the matched step, or {@code -1} when the code is wrong
   */
  public static long matchStep(String base32Secret, String candidate, long nowEpochSeconds) {
    if (base32Secret == null || candidate == null) {
      return -1;
    }
    String normalised = candidate.replace(" ", "").trim();
    if (!normalised.matches("\\d{6}")) {
      return -1;
    }
    long current = stepAt(nowEpochSeconds);
    for (long step = current - 1; step <= current + 1; step++) {
      // Constant-time comparison is not required: the value is a short-lived code over a channel
      // that is already rate limited, and the response is uniform either way.
      if (normalised.equals(codeAt(base32Secret, step))) {
        return step;
      }
    }
    return -1;
  }

  /** The `otpauth://` URI an authenticator app scans. */
  public static String provisioningUri(String issuer, String accountName, String base32Secret) {
    // The colon between issuer and account is structural and stays literal; each side is encoded
    // separately. Encoding the whole label turns the colon into %3A, which some authenticator apps
    // then display as part of the account name.
    String label = urlEncode(issuer) + ":" + urlEncode(accountName);
    return "otpauth://totp/"
        + label
        + "?secret="
        + base32Secret
        + "&issuer="
        + urlEncode(issuer)
        + "&algorithm=SHA1&digits="
        + DIGITS
        + "&period="
        + PERIOD_SECONDS;
  }

  // --- Base32 (RFC 4648, no padding) ---------------------------------------

  static String base32Encode(byte[] data) {
    StringBuilder out = new StringBuilder((data.length * 8 + 4) / 5);
    int buffer = 0;
    int bitsLeft = 0;
    for (byte b : data) {
      buffer = (buffer << 8) | (b & 0xff);
      bitsLeft += 8;
      while (bitsLeft >= 5) {
        out.append(BASE32_ALPHABET[(buffer >> (bitsLeft - 5)) & 0x1f]);
        bitsLeft -= 5;
      }
    }
    if (bitsLeft > 0) {
      out.append(BASE32_ALPHABET[(buffer << (5 - bitsLeft)) & 0x1f]);
    }
    return out.toString();
  }

  static byte[] base32Decode(String encoded) {
    String cleaned = encoded.replace("=", "").replace(" ", "").toUpperCase();
    int buffer = 0;
    int bitsLeft = 0;
    byte[] out = new byte[cleaned.length() * 5 / 8];
    int index = 0;
    for (int i = 0; i < cleaned.length(); i++) {
      int value = indexOf(cleaned.charAt(i));
      if (value < 0) {
        throw new IllegalArgumentException("Not a Base32 character: " + cleaned.charAt(i));
      }
      buffer = (buffer << 5) | value;
      bitsLeft += 5;
      if (bitsLeft >= 8) {
        out[index++] = (byte) ((buffer >> (bitsLeft - 8)) & 0xff);
        bitsLeft -= 8;
      }
    }
    return out;
  }

  private static int indexOf(char c) {
    for (int i = 0; i < BASE32_ALPHABET.length; i++) {
      if (BASE32_ALPHABET[i] == c) {
        return i;
      }
    }
    return -1;
  }

  private static String urlEncode(String value) {
    return java.net.URLEncoder.encode(value, java.nio.charset.StandardCharsets.UTF_8)
        .replace("+", "%20");
  }

  /** Exposed for the audit note only; never log a secret. */
  static String fingerprint(String base32Secret) {
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256")
              .digest(base32Secret.getBytes(java.nio.charset.StandardCharsets.UTF_8));
      return java.util.HexFormat.of().formatHex(digest, 0, 4);
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException(e);
    }
  }
}
