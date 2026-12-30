package com.cargem.integration.internal.whatsapp;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Meta's signature: {@code X-Hub-Signature-256: sha256=} and the HMAC-SHA256 of the raw request
 * body keyed with the app secret, in hex.
 */
public final class WhatsAppSignature {

  public static final String HEADER = "X-Hub-Signature-256";
  private static final String PREFIX = "sha256=";
  private static final int HEX_LENGTH = 64;

  private WhatsAppSignature() {}

  /** Whether the header signs exactly these bytes. Compared in constant time. */
  static boolean matches(byte[] body, String header, byte[] appSecret) {
    if (appSecret.length == 0
        || header == null
        || !header.startsWith(PREFIX)
        || header.length() != PREFIX.length() + HEX_LENGTH) {
      return false;
    }
    byte[] given;
    try {
      given = HexFormat.of().parseHex(header.substring(PREFIX.length()));
    } catch (IllegalArgumentException ex) {
      return false;
    }
    return MessageDigest.isEqual(given, hmac(body, appSecret));
  }

  private static byte[] hmac(byte[] body, byte[] appSecret) {
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(appSecret, "HmacSHA256"));
      return mac.doFinal(body);
    } catch (GeneralSecurityException ex) {
      throw new IllegalStateException("HmacSHA256 is not available", ex);
    }
  }
}
