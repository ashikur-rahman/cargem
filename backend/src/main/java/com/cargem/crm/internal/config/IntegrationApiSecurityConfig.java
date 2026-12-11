package com.cargem.crm.internal.config;

import com.cargem.crm.internal.intake.ApiKeyAuthenticationFilter;
import com.cargem.crm.internal.service.ApiKeyService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * A separate, stateless chain for the partner API (ADR-092).
 *
 * <p>It accepts no session cookie and disables CSRF for this path only. CSRF protects cookie
 * authentication; this path authenticates by API key and has no cookie to protect. Recorded as a
 * deliberate departure from AGENTS §6.7 rather than done quietly.
 */
@Configuration
public class IntegrationApiSecurityConfig {

  @Bean
  @Order(1)
  public SecurityFilterChain integrationApiChain(HttpSecurity http, ApiKeyService keys)
      throws Exception {
    ApiKeyAuthenticationFilter filter = new ApiKeyAuthenticationFilter(keys);

    http.securityMatcher("/api/v1/integration/**")
        .csrf(AbstractHttpConfigurer::disable)
        .cors(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .requestCache(AbstractHttpConfigurer::disable)
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
        .addFilterBefore(filter, UsernamePasswordAuthenticationFilter.class)
        .exceptionHandling(
            ex ->
                ex.authenticationEntryPoint(
                        (request, response, failure) ->
                            write(response, 401, "UNAUTHENTICATED", "A valid API key is required."))
                    .accessDeniedHandler(
                        (request, response, failure) ->
                            write(
                                response,
                                403,
                                "FORBIDDEN",
                                "This key does not carry the required scope.")));

    return http.build();
  }

  private static void write(HttpServletResponse response, int status, String code, String detail) {
    response.setStatus(status);
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    try {
      response
          .getWriter()
          .write(
              """
              {"type":"https://cargem.local/problems/%s","title":"%s","status":%d,"code":"%s","detail":"%s"}\
              """
                  .formatted(
                      code.toLowerCase().replace('_', '-'),
                      status == 401 ? "Unauthenticated" : "Forbidden",
                      status,
                      code,
                      detail));
    } catch (java.io.IOException ex) {
      throw new IllegalStateException("Could not write the problem response", ex);
    }
  }
}
