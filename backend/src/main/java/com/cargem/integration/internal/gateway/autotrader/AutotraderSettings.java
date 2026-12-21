package com.cargem.integration.internal.gateway.autotrader;

import java.time.Duration;
import java.time.Period;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Autotrader Connect settings, all from environment variables (AGENTS §6.7, ADR-132). The key and
 * secret are held here only to request a token; they are never logged, stored, audited or returned.
 *
 * <p>{@code AUTOTRADER_ADVERTISER_IDS} lists the advertiser ids to fetch, comma-separated; an id
 * may name a site as {@code 123456=RAINHAM}, otherwise its leads go to the default site.
 */
@Component
public class AutotraderSettings {

  static final String SANDBOX_URL = "https://api-sandbox.autotrader.co.uk";
  static final String PRODUCTION_URL = "https://api.autotrader.co.uk";

  private final String environment;
  private final String apiKey;
  private final String apiSecret;
  private final Map<String, String> advertisers;
  private final boolean pollEnabled;
  private final Duration pollInterval;
  private final Period lookback;
  private final String dealershipCode;
  private final String baseUrl;
  private final int pageSize;
  private final int maxPages;

  public AutotraderSettings(
      @Value("${cargem.integration.autotrader.environment:}") String environment,
      @Value("${cargem.integration.autotrader.api-key:}") String apiKey,
      @Value("${cargem.integration.autotrader.api-secret:}") String apiSecret,
      @Value("${cargem.integration.autotrader.advertiser-ids:}") String advertiserIds,
      @Value("${cargem.integration.autotrader.poll-enabled:false}") boolean pollEnabled,
      @Value("${cargem.integration.autotrader.poll-interval:PT5M}") Duration pollInterval,
      @Value("${cargem.integration.autotrader.lookback:P30D}") Period lookback,
      @Value("${cargem.integration.autotrader.dealership-code:CARGEM}") String dealershipCode,
      @Value("${cargem.integration.autotrader.base-url:}") String baseUrl,
      @Value("${cargem.integration.autotrader.page-size:50}") int pageSize,
      @Value("${cargem.integration.autotrader.max-pages:10}") int maxPages) {
    this.environment = trim(environment).toLowerCase(Locale.ROOT);
    this.apiKey = trim(apiKey);
    this.apiSecret = trim(apiSecret);
    Map<String, String> ids = new LinkedHashMap<>();
    for (String entry : trim(advertiserIds).split(",")) {
      String e = entry.trim();
      if (e.isEmpty()) continue;
      int eq = e.indexOf('=');
      String id = (eq < 0 ? e : e.substring(0, eq)).trim();
      String site = eq < 0 ? null : e.substring(eq + 1).trim();
      // Only digits: an id goes into a query string, so nothing else is accepted.
      if (id.matches("\\d{1,12}")) {
        ids.put(id, site == null || site.isEmpty() ? null : site);
      }
    }
    this.advertisers = Collections.unmodifiableMap(ids);
    this.pollEnabled = pollEnabled;
    this.pollInterval =
        pollInterval.compareTo(Duration.ofMinutes(1)) < 0 ? Duration.ofMinutes(1) : pollInterval;
    this.lookback = lookback;
    this.dealershipCode = trim(dealershipCode).toUpperCase(Locale.ROOT);
    String base = trim(baseUrl);
    if (base.isEmpty()) {
      base = "production".equals(this.environment) ? PRODUCTION_URL : SANDBOX_URL;
    }
    this.baseUrl = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
    this.pageSize = Math.max(1, Math.min(100, pageSize));
    this.maxPages = Math.max(1, maxPages);
  }

  /** Names of what is missing or invalid, never values. */
  public List<String> missingSettings() {
    List<String> missing = new ArrayList<>();
    if (!"sandbox".equals(environment) && !"production".equals(environment)) {
      missing.add("AUTOTRADER_ENV");
    }
    if (apiKey.isEmpty()) missing.add("AUTOTRADER_API_KEY");
    if (apiSecret.isEmpty()) missing.add("AUTOTRADER_API_SECRET");
    if (advertisers.isEmpty()) missing.add("AUTOTRADER_ADVERTISER_IDS");
    return missing;
  }

  public String environment() {
    return "production".equals(environment) ? "production" : "sandbox";
  }

  String apiKey() {
    return apiKey;
  }

  String apiSecret() {
    return apiSecret;
  }

  /** Advertiser id to site code (null for the default site). */
  public Map<String, String> advertisers() {
    return advertisers;
  }

  public boolean pollEnabled() {
    return pollEnabled;
  }

  public Duration pollInterval() {
    return pollInterval;
  }

  public Period lookback() {
    return lookback;
  }

  public String dealershipCode() {
    return dealershipCode;
  }

  public String baseUrl() {
    return baseUrl;
  }

  public int pageSize() {
    return pageSize;
  }

  public int maxPages() {
    return maxPages;
  }

  private static String trim(String value) {
    return value == null ? "" : value.trim();
  }
}
