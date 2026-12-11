package com.cargem.crm.internal.intake;

import com.cargem.crm.internal.service.ApiKeyService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authenticates a partner request by API key. The key is never logged, echoed or audited.
 *
 * <p>Constructed by the integration security chain rather than registered as a component, so it
 * does not run twice as a servlet filter.
 */
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

  private static final String BEARER = "Bearer ";

  private final ApiKeyService keys;

  public ApiKeyAuthenticationFilter(ApiKeyService keys) {
    this.keys = keys;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {

    String header = request.getHeader("Authorization");
    if (header == null || !header.regionMatches(true, 0, BEARER, 0, BEARER.length())) {
      chain.doFilter(request, response);
      return;
    }

    String raw = header.substring(BEARER.length()).trim();
    var client = keys.authenticate(raw);
    if (client.isEmpty()) {
      writeProblem(response, "UNAUTHENTICATED", "A valid API key is required.");
      return;
    }

    var authorities = client.get().scopes().stream().map(SimpleGrantedAuthority::new).toList();
    var authentication =
        UsernamePasswordAuthenticationToken.authenticated(client.get(), null, authorities);
    SecurityContextHolder.getContext().setAuthentication(authentication);
    try {
      chain.doFilter(request, response);
    } finally {
      SecurityContextHolder.clearContext();
    }
  }

  private static void writeProblem(HttpServletResponse response, String code, String detail)
      throws IOException {
    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    response
        .getWriter()
        .write(
            """
            {"type":"https://cargem.local/problems/%s","title":"Unauthenticated","status":401,"code":"%s","detail":"%s"}\
            """
                .formatted(code.toLowerCase().replace('_', '-'), code, detail));
  }
}
