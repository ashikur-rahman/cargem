package com.cargem.integration.internal.mailbox;

import java.time.Duration;
import java.time.Period;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * The Microsoft 365 mailbox settings, all from environment variables (AGENTS §6.7; ADR-102). The
 * secret is held here only to request a token; it is never logged, stored, audited or returned.
 */
@Component
public class M365Settings {

  private final String mailbox;
  private final String tenantId;
  private final String clientId;
  private final String clientSecret;
  private final boolean enabled;
  private final String folder;
  private final Duration pollInterval;
  private final Period backfill;
  private final String dealershipCode;
  private final String graphBaseUrl;
  private final String loginBaseUrl;
  private final int maxPerCheck;

  public M365Settings(
      @Value("${cargem.integration.m365.mailbox:}") String mailbox,
      @Value("${cargem.integration.m365.tenant-id:}") String tenantId,
      @Value("${cargem.integration.m365.client-id:}") String clientId,
      @Value("${cargem.integration.m365.client-secret:}") String clientSecret,
      @Value("${cargem.integration.m365.enabled:true}") boolean enabled,
      @Value("${cargem.integration.m365.folder:inbox}") String folder,
      @Value("${cargem.integration.m365.poll-interval:PT10M}") Duration pollInterval,
      @Value("${cargem.integration.m365.backfill:P1D}") Period backfill,
      @Value("${cargem.integration.m365.dealership-code:CARGEM}") String dealershipCode,
      @Value("${cargem.integration.m365.graph-base-url:https://graph.microsoft.com/v1.0}")
          String graphBaseUrl,
      @Value("${cargem.integration.m365.login-base-url:https://login.microsoftonline.com}")
          String loginBaseUrl,
      @Value("${cargem.integration.m365.max-per-check:200}") int maxPerCheck) {
    this.mailbox = trim(mailbox).toLowerCase(java.util.Locale.ROOT);
    this.tenantId = trim(tenantId);
    this.clientId = trim(clientId);
    this.clientSecret = trim(clientSecret);
    this.enabled = enabled;
    this.folder = trim(folder).isEmpty() ? "inbox" : trim(folder);
    this.pollInterval = pollInterval;
    this.backfill = backfill;
    this.dealershipCode = trim(dealershipCode).toUpperCase(java.util.Locale.ROOT);
    this.graphBaseUrl = stripSlash(graphBaseUrl);
    this.loginBaseUrl = stripSlash(loginBaseUrl);
    this.maxPerCheck = Math.max(1, maxPerCheck);
  }

  /** All four values present and not switched off with {@code M365_ENABLED=false}. */
  public boolean configured() {
    return enabled
        && !mailbox.isEmpty()
        && !tenantId.isEmpty()
        && !clientId.isEmpty()
        && !clientSecret.isEmpty();
  }

  /** Which required values are missing, by variable name only. */
  public java.util.List<String> missing() {
    java.util.List<String> out = new java.util.ArrayList<>();
    if (mailbox.isEmpty()) out.add("M365_EMAIL");
    if (tenantId.isEmpty()) out.add("M365_TENANT_ID");
    if (clientId.isEmpty()) out.add("M365_CLIENT_ID");
    if (clientSecret.isEmpty()) out.add("M365_CLIENT_SECRET");
    return out;
  }

  public boolean enabled() {
    return enabled;
  }

  public String mailbox() {
    return mailbox;
  }

  String tenantId() {
    return tenantId;
  }

  String clientId() {
    return clientId;
  }

  String clientSecret() {
    return clientSecret;
  }

  public String folder() {
    return folder;
  }

  public Duration pollInterval() {
    return pollInterval;
  }

  public Period backfill() {
    return backfill;
  }

  public String dealershipCode() {
    return dealershipCode;
  }

  String graphBaseUrl() {
    return graphBaseUrl;
  }

  String loginBaseUrl() {
    return loginBaseUrl;
  }

  public int maxPerCheck() {
    return maxPerCheck;
  }

  @Override
  public String toString() {
    // Never print the secret, even by accident in a log line.
    return "M365Settings[mailbox=" + mailbox + ", configured=" + configured() + "]";
  }

  private static String trim(String value) {
    return value == null ? "" : value.trim();
  }

  private static String stripSlash(String url) {
    String u = trim(url);
    return u.endsWith("/") ? u.substring(0, u.length() - 1) : u;
  }
}
