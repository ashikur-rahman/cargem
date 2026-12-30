package com.cargem.integration.internal.whatsapp;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * WhatsApp Cloud API settings, all from environment variables (AGENTS §6.7, ADR-160). The app
 * secret and the verify token are never logged, stored, audited or returned.
 */
@Component
public class WhatsAppSettings {

  private final boolean receiving;
  private final String appSecret;
  private final String verifyToken;
  private final String phoneNumberId;
  private final String dealershipCode;

  public WhatsAppSettings(
      @Value("${cargem.integration.whatsapp.enabled:false}") boolean receiving,
      @Value("${cargem.integration.whatsapp.app-secret:}") String appSecret,
      @Value("${cargem.integration.whatsapp.verify-token:}") String verifyToken,
      @Value("${cargem.integration.whatsapp.phone-number-id:}") String phoneNumberId,
      @Value("${cargem.integration.whatsapp.dealership-code:CARGEM}") String dealershipCode) {
    this.receiving = receiving;
    this.appSecret = trim(appSecret);
    this.verifyToken = trim(verifyToken);
    this.phoneNumberId = trim(phoneNumberId);
    this.dealershipCode = trim(dealershipCode).toUpperCase(Locale.ROOT);
  }

  /** Names of what is missing or invalid, never values. */
  public List<String> missingSettings() {
    List<String> missing = new ArrayList<>();
    if (appSecret.isEmpty()) missing.add("WHATSAPP_APP_SECRET");
    if (verifyToken.isEmpty()) missing.add("WHATSAPP_VERIFY_TOKEN");
    if (!phoneNumberId.matches("\\d{5,20}")) missing.add("WHATSAPP_PHONE_NUMBER_ID");
    return missing;
  }

  public boolean configured() {
    return missingSettings().isEmpty();
  }

  /** The receiving switch ({@code WHATSAPP_ENABLED}). */
  public boolean receiving() {
    return receiving;
  }

  byte[] appSecret() {
    return appSecret.getBytes(StandardCharsets.UTF_8);
  }

  byte[] verifyToken() {
    return verifyToken.getBytes(StandardCharsets.UTF_8);
  }

  /** Meta's id of Cargem's WhatsApp number; not a secret. */
  public String phoneNumberId() {
    return phoneNumberId;
  }

  public String dealershipCode() {
    return dealershipCode;
  }

  private static String trim(String value) {
    return value == null ? "" : value.trim();
  }
}
