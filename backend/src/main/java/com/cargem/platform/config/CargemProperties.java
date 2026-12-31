package com.cargem.platform.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Typed access to the {@code cargem.*} configuration block. */
@ConfigurationProperties(prefix = "cargem")
public record CargemProperties(
    Security security, Email email, Bootstrap bootstrap, Storage storage, App app) {

  public record Security(
      Session session, Password password, Login login, RateLimit rateLimit, Recovery recovery) {}

  /** Administrator-assisted recovery. */
  public record Recovery(int temporaryPasswordHours, int temporaryPasswordBytes) {}

  /** Sender identity for transactional mail. The transport itself is configuration (OD-009). */
  public record Email(String from) {}

  public record Session(
      int idleMinutes, int absoluteHours, int maxConcurrentPerUser, int maxConcurrentPerAdmin) {}

  public record Password(int minLength, int maxLength, int historyDepth) {}

  public record Login(int maxFailures, int lockoutMinutes) {}

  /**
   * ADR-164. An address is shared by a whole office, so its limits are the higher ones; the limit
   * that protects a person counts by account.
   *
   * @param loginPerMinutePerIp wrong sign-ins from one address in a minute
   * @param forgotPasswordPerHourPerIp resets asked for from one address in an hour
   * @param forgotPasswordPerHourPerAccount resets asked for one username or email in an hour
   */
  public record RateLimit(
      int loginPerMinutePerIp,
      int forgotPasswordPerHourPerIp,
      int forgotPasswordPerHourPerAccount) {}

  /**
   * Break-glass administrator. {@code adminUsername} is the sign-in identity; when it is blank the
   * local part of {@code adminEmail} is used, so an existing deployment keeps working. The address
   * is optional contact data, not a login requirement.
   */
  /**
   * The start-up administrator. {@code dealershipCode} names the dealership they administer; blank
   * means "the only active dealership" (V22).
   */
  /**
   * Start-up bootstrap settings. {@code platformAdmins} is a comma-separated list of usernames that
   * receive {@code platform.admin.manage} once, at the first start-up where all of them are ready
   * (TQ-20).
   */
  public record Bootstrap(
      String adminUsername,
      String adminEmail,
      String adminPassword,
      String dealershipCode,
      String platformAdmins) {}

  public record Storage(String root, long maxBytes) {}

  public record App(String baseUrl) {}
}
