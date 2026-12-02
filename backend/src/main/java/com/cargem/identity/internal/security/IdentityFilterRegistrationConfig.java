package com.cargem.identity.internal.security;

import jakarta.servlet.Filter;
import java.util.EnumSet;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Stops Spring Boot from registering {@link SecurityVersionFilter} a second time as a plain servlet
 * filter. It is installed inside the Spring Security chain by {@code platform}; a duplicate
 * registration outside that chain would run before authentication and therefore never see a
 * principal.
 */
@Configuration
public class IdentityFilterRegistrationConfig {

  @Bean
  public FilterRegistrationBean<Filter> disableAutomaticSecurityVersionFilter(
      SecurityVersionFilter filter) {
    FilterRegistrationBean<Filter> registration = new FilterRegistrationBean<>(filter);
    registration.setEnabled(false);
    registration.setDispatcherTypes(EnumSet.noneOf(jakarta.servlet.DispatcherType.class));
    return registration;
  }
}
