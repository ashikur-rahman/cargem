package com.cargem.identity.internal.service;

import com.cargem.platform.config.CargemProperties;
import java.security.SecureRandom;
import java.util.Base64;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Ensures there is always at least one active administrator.
 *
 * <p>If no active SYSTEM_ADMIN exists at startup, one is created from {@code BOOTSTRAP_ADMIN_EMAIL}
 * and either {@code BOOTSTRAP_ADMIN_PASSWORD} or a generated password written once to the log with
 * a forced change. This break-glass path is what makes the "last admin cannot be removed" rule
 * safe: you can always get back in.
 */
@Component
public class BootstrapAdminInitialiser implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(BootstrapAdminInitialiser.class);

  private final AdminBootstrapService bootstrap;
  private final CargemProperties properties;

  public BootstrapAdminInitialiser(AdminBootstrapService bootstrap, CargemProperties properties) {
    this.bootstrap = bootstrap;
    this.properties = properties;
  }

  @Override
  public void run(ApplicationArguments args) {
    CargemProperties.Bootstrap settings = properties.bootstrap();
    String email = settings == null ? null : settings.adminEmail();
    String configuredUsername = settings == null ? null : settings.adminUsername();

    // A username is required to sign in; an address no longer is. When no username is configured,
    // derive it from the address so an existing deployment keeps bootstrapping unchanged.
    String username = configuredUsername;
    if ((username == null || username.isBlank()) && email != null && !email.isBlank()) {
      username = deriveUsername(email);
    }
    if (username == null || username.isBlank()) {
      log.warn(
          "Neither BOOTSTRAP_ADMIN_USERNAME nor BOOTSTRAP_ADMIN_EMAIL is set; skipping admin "
              + "bootstrap. Set one to ensure access.");
      return;
    }

    // An administrator belongs to a dealership (V22). The bootstrap never guesses which one.
    String dealershipCode = settings.dealershipCode();
    var dealership = bootstrap.resolveDealership(dealershipCode);
    if (dealership.isEmpty()) {
      log.warn(
          "No single active dealership matches BOOTSTRAP_ADMIN_DEALERSHIP={}; skipping admin "
              + "bootstrap. Set it to the dealership code to ensure access.",
          dealershipCode == null ? "" : dealershipCode);
      return;
    }

    if (bootstrap.hasActiveAdmin(dealership.get())) {
      log.info("An active administrator already exists; bootstrap not required.");
      return;
    }

    String rawPassword = settings.adminPassword();
    boolean generated = false;
    if (rawPassword == null || rawPassword.isBlank()) {
      rawPassword = generatePassword();
      generated = true;
    }

    bootstrap.ensureAdministrator(dealership.get(), username, email, rawPassword, true);

    if (generated) {
      log.warn(
          "Bootstrap administrator created username={} temporaryPassword={} (change on first login)",
          username,
          rawPassword);
    } else {
      log.info("Bootstrap administrator ensured for {}", username);
    }
  }

  /**
   * Mirror the V13 backfill rule: the address local part, sanitised to the username character set.
   */
  private static String deriveUsername(String email) {
    String local = email.trim().toLowerCase().split("@")[0].replaceAll("[^a-z0-9._-]", "");
    if (local.length() < 3) {
      return "admin";
    }
    return local.length() > 48 ? local.substring(0, 48) : local;
  }

  private static String generatePassword() {
    byte[] bytes = new byte[18];
    new SecureRandom().nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }
}
