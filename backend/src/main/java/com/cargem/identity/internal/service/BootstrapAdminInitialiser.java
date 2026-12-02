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
    String email = properties.bootstrap() == null ? null : properties.bootstrap().adminEmail();
    if (email == null || email.isBlank()) {
      log.warn(
          "BOOTSTRAP_ADMIN_EMAIL is not set; skipping admin bootstrap. Set it to ensure access.");
      return;
    }

    if (bootstrap.hasActiveAdmin()) {
      log.info("An active administrator already exists; bootstrap not required.");
      return;
    }

    String rawPassword = properties.bootstrap().adminPassword();
    boolean generated = false;
    if (rawPassword == null || rawPassword.isBlank()) {
      rawPassword = generatePassword();
      generated = true;
    }

    bootstrap.ensureAdministrator(email, rawPassword, true);

    if (generated) {
      log.warn(
          "Bootstrap administrator created email={} temporaryPassword={} (change on first login)",
          email,
          rawPassword);
    } else {
      log.info("Bootstrap administrator ensured for {}", email);
    }
  }

  private static String generatePassword() {
    byte[] bytes = new byte[18];
    new SecureRandom().nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }
}
