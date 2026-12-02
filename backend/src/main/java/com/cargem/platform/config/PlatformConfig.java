package com.cargem.platform.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Application-wide beans that must be deterministic in tests. */
@Configuration
public class PlatformConfig {

  public static final ZoneId DISPLAY_ZONE = ZoneId.of("Europe/London");

  /**
   * The clock is always UTC for storage. Formatting to Europe/London is a presentation concern and
   * happens in the web layer, never in the domain.
   */
  @Bean
  public Clock clock() {
    return Clock.systemUTC();
  }
}
