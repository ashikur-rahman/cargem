package com.cargem.integration.internal.whatsapp;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * WhatsApp Cloud API settings, all from environment variables (AGENTS §6.7, ADR-160). The app
 * secret, the verify token and the access token are never logged, stored, audited or returned.
 */
@Component
public class WhatsAppSettings {

  private final boolean receiving;
  private final String appSecret;
  private final String verifyToken;
  private final String phoneNumberId;
  private final String dealershipCode;
  private final boolean sendSwitch;
  private final String accessToken;
  private final String accountId;
  private final String graphUrl;
  private final java.util.Set<String> allowedRecipients;

  public WhatsAppSettings(
      @Value("${cargem.integration.whatsapp.enabled:false}") boolean receiving,
      @Value("${cargem.integration.whatsapp.app-secret:}") String appSecret,
      @Value("${cargem.integration.whatsapp.verify-token:}") String verifyToken,
      @Value("${cargem.integration.whatsapp.phone-number-id:}") String phoneNumberId,
      @Value("${cargem.integration.whatsapp.dealership-code:CARGEM}") String dealershipCode,
      @Value("${cargem.integration.whatsapp.send-enabled:false}") boolean sendSwitch,
      @Value("${cargem.integration.whatsapp.access-token:}") String accessToken,
      @Value("${cargem.integration.whatsapp.business-account-id:}") String accountId,
      @Value("${cargem.integration.whatsapp.graph-url:https://graph.facebook.com}") String graphUrl,
      @Value("${cargem.integration.whatsapp.graph-version:v27.0}") String graphVersion,
      @Value("${cargem.integration.whatsapp.allowed-recipients:}") String allowedRecipients) {
    this.receiving = receiving;
    this.appSecret = trim(appSecret);
    this.verifyToken = trim(verifyToken);
    this.phoneNumberId = trim(phoneNumberId);
    this.dealershipCode = trim(dealershipCode).toUpperCase(Locale.ROOT);
    this.sendSwitch = sendSwitch;
    this.accessToken = trim(accessToken);
    this.accountId = trim(accountId);
    this.graphUrl = trim(graphUrl) + "/" + trim(graphVersion);
    this.allowedRecipients =
        java.util.Arrays.stream(trim(allowedRecipients).split("[,;]"))
            .map(v -> v.replaceAll("[^0-9]", ""))
            .filter(v -> !v.isEmpty())
            .collect(java.util.stream.Collectors.toUnmodifiableSet());
  }

  /** What sending still needs, by name; empty when it is ready to be switched on. */
  public List<String> missingForSending() {
    List<String> missing = new ArrayList<>();
    if (accessToken.isEmpty()) missing.add("WHATSAPP_ACCESS_TOKEN");
    if (!accountId.matches("\\d{5,20}")) missing.add("WHATSAPP_BUSINESS_ACCOUNT_ID");
    if (!phoneNumberId.matches("\\d{5,20}")) missing.add("WHATSAPP_PHONE_NUMBER_ID");
    return missing;
  }

  /** An access token is there, so customers' files can be fetched, also before sending is on. */
  public boolean canAskMeta() {
    return !accessToken.isEmpty() && phoneNumberId.matches("\\d{5,20}");
  }

  /** The sending switch ({@code WHATSAPP_SEND_ENABLED}) is on and nothing is missing. */
  public boolean sending() {
    return sendSwitch && missingForSending().isEmpty();
  }

  public boolean sendSwitch() {
    return sendSwitch;
  }

  /** Meta's access token: never logged, stored, audited or returned. */
  String accessToken() {
    return accessToken;
  }

  /** Meta's id of the WhatsApp Business account; not a secret. */
  String accountId() {
    return accountId;
  }

  /** The Graph API's address with its version. */
  String graphUrl() {
    return graphUrl;
  }

  /** Digits of the only phones this server may write to; empty for no limit. */
  public java.util.Set<String> allowedRecipients() {
    return allowedRecipients;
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
