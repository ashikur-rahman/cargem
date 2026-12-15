package com.cargem.identity.internal.service;

import com.cargem.platform.config.CargemProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Runs the one-time platform administrator bootstrap at start-up (TQ-20). It never stops the
 * application: a run that cannot complete logs why and is tried again at the next start-up.
 */
@Component
public class PlatformBootstrapInitialiser implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(PlatformBootstrapInitialiser.class);

  private final PlatformBootstrapService bootstrap;
  private final CargemProperties properties;

  public PlatformBootstrapInitialiser(
      PlatformBootstrapService bootstrap, CargemProperties properties) {
    this.bootstrap = bootstrap;
    this.properties = properties;
  }

  @Override
  public void run(ApplicationArguments args) {
    CargemProperties.Bootstrap settings = properties.bootstrap();
    PlatformBootstrapService.Result result =
        bootstrap.run(settings == null ? null : settings.platformAdmins());
    switch (result.outcome()) {
      case NOT_CONFIGURED -> log.debug("BOOTSTRAP_PLATFORM_ADMINS is not set; nothing to do.");
      case ALREADY_DONE ->
          log.info("Platform administrators already assigned; BOOTSTRAP_PLATFORM_ADMINS ignored.");
      case TOO_FEW ->
          log.warn(
              "BOOTSTRAP_PLATFORM_ADMINS names fewer than two users {}; nobody assigned. Two are"
                  + " required, because nobody may assign platform authority to themselves.",
              result.usernames());
      case USER_NOT_READY ->
          log.warn(
              "Platform bootstrap waiting: {} not found, not ACTIVE, or without an active"
                  + " dealership membership. Nobody assigned; retried at the next start-up.",
              result.usernames());
      case ASSIGNED ->
          log.info(
              "Platform bootstrap complete: platform.admin.manage and platform.roles.manage assigned to {}.",
              result.usernames());
    }
  }
}
