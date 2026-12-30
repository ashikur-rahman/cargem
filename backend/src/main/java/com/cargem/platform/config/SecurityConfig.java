package com.cargem.platform.config;

import com.cargem.platform.api.security.SecurityChainFilter;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.context.NullSecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.session.HttpSessionEventPublisher;

/**
 * Security configuration.
 *
 * <p>Default-deny: every request is authenticated unless it is one of the explicitly public
 * endpoints. CSRF is enabled for everything a browser calls; the one address without it is the
 * WhatsApp webhook, which Meta calls and signs (ADR-160). Sessions are server-side (Spring Session
 * JDBC) and the cookie is {@code __Host-} prefixed, HttpOnly and SameSite=Lax.
 *
 * <p>Method security is enabled so that {@code @PreAuthorize} on controllers is the single
 * authorization mechanism; an ArchUnit test asserts every mutating endpoint carries one.
 *
 * <p>Note on dependencies: this package must not reference any business module's types. Additional
 * filters arrive as plain {@link Filter} beans, so {@code platform} stays at the bottom of the
 * dependency graph. Identity contributes its stale-session filter through that mechanism.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

  @Bean
  public PasswordEncoder passwordEncoder() {
    // Argon2id: salt 16 bytes, hash 32 bytes, parallelism 1, memory 19456 KiB, iterations 2
    // (NFR-011).
    return new Argon2PasswordEncoder(16, 32, 1, 19456, 2);
  }

  @Bean
  public HttpSessionEventPublisher httpSessionEventPublisher() {
    return new HttpSessionEventPublisher();
  }

  /**
   * The WhatsApp webhook only (ADR-160). Meta has no session and no CSRF token: its signature over
   * the raw body is the credential, checked by the integration module before anything is read. This
   * chain ignores sessions, so a signed-in browser gains nothing here, and any verb but the two
   * Meta uses is refused.
   */
  @Bean
  @Order(1)
  public SecurityFilterChain whatsAppWebhookChain(HttpSecurity http) throws Exception {
    String path = "/api/v1/webhooks/whatsapp";
    http.securityMatcher(path)
        .csrf(AbstractHttpConfigurer::disable)
        .cors(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .requestCache(AbstractHttpConfigurer::disable)
        .securityContext(c -> c.securityContextRepository(new NullSecurityContextRepository()))
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            auth ->
                auth.requestMatchers(HttpMethod.GET, path)
                    .permitAll()
                    .requestMatchers(HttpMethod.POST, path)
                    .permitAll()
                    .anyRequest()
                    .denyAll())
        .exceptionHandling(
            ex ->
                ex.authenticationEntryPoint(
                    (request, response, authException) ->
                        writeProblem(
                            response,
                            403,
                            "FORBIDDEN",
                            "You do not have permission to perform this action.")));
    return http.build();
  }

  @Bean
  public SecurityFilterChain filterChain(
      HttpSecurity http, List<SecurityChainFilter> postAuthenticationFilters) throws Exception {

    // Eager CSRF token resolution so the SPA receives the cookie on first load.
    CsrfTokenRequestAttributeHandler csrfHandler = new CsrfTokenRequestAttributeHandler();
    csrfHandler.setCsrfRequestAttributeName(null);

    CookieCsrfTokenRepository csrfRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();
    csrfRepository.setCookiePath("/");
    csrfRepository.setCookieName("XSRF-TOKEN");
    csrfRepository.setHeaderName("X-XSRF-TOKEN");

    http.securityMatcher("/api/**", "/actuator/**")
        .csrf(csrf -> csrf.csrfTokenRepository(csrfRepository).csrfTokenRequestHandler(csrfHandler))
        .cors(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .requestCache(AbstractHttpConfigurer::disable)
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
        .authorizeHttpRequests(
            auth ->
                auth
                    // Public by design: sign-in, CSRF bootstrap, password recovery, health,
                    // customer links.
                    .requestMatchers("/actuator/**")
                    .permitAll()
                    .requestMatchers("/api/v1/meta/**")
                    .permitAll()
                    .requestMatchers("/api/v1/auth/login")
                    .permitAll()
                    .requestMatchers("/api/v1/auth/csrf")
                    .permitAll()
                    .requestMatchers("/api/v1/auth/forgot-password")
                    .permitAll()
                    .requestMatchers("/api/v1/auth/reset-password")
                    .permitAll()
                    .requestMatchers("/api/v1/auth/accept-invitation")
                    .permitAll()
                    .requestMatchers("/v3/api-docs/**", "/swagger-ui/**")
                    .permitAll()
                    // A customer link (ADR-120): the token is the credential and opens one
                    // document; no session is created. CSRF still applies.
                    .requestMatchers("/api/v1/public/**")
                    .permitAll()
                    // Everything else requires authentication; per-endpoint permission checks
                    // are applied by @PreAuthorize.
                    .anyRequest()
                    .authenticated())
        .exceptionHandling(
            ex ->
                ex.authenticationEntryPoint(
                        (request, response, authException) ->
                            writeProblem(
                                response, 401, "UNAUTHENTICATED", "Authentication is required."))
                    .accessDeniedHandler(
                        (request, response, denied) ->
                            writeProblem(
                                response,
                                403,
                                "FORBIDDEN",
                                "You do not have permission to perform this action.")));

    // Modules that need to inspect every authenticated request implement SecurityChainFilter;
    // platform installs them after authentication so a principal is available.
    for (SecurityChainFilter filter : postAuthenticationFilters) {
      http.addFilterAfter(filter, UsernamePasswordAuthenticationFilter.class);
    }

    return http.build();
  }

  private static void writeProblem(
      HttpServletResponse response, int status, String code, String detail) throws IOException {
    response.setStatus(status);
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    // Hand-built to avoid depending on Jackson here and to guarantee no stack trace escapes.
    response
        .getWriter()
        .write(
            """
            {"type":"https://cargem.local/problems/%s","title":"%s","status":%d,"code":"%s","detail":"%s"}\
            """
                .formatted(
                    code.toLowerCase().replace('_', '-'),
                    code.equals("UNAUTHENTICATED") ? "Unauthenticated" : "Forbidden",
                    status,
                    code,
                    detail));
  }
}
