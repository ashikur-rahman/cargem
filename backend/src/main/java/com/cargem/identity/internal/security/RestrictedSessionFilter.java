package com.cargem.identity.internal.security;

import com.cargem.platform.api.security.SecurityChainFilter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Confines a restricted session to the endpoints that clear its restriction.
 *
 * <p>A session established with a temporary password, or one that has not yet enrolled a second
 * factor, is a real authenticated session. This filter is what stops it being a usable one:
 * everything outside the allow-list is refused with 403, so a new endpoint is protected by default
 * rather than reachable because someone forgot to add a check.
 *
 * <p>The allow-list lives in {@link RestrictionPolicy}, which is pure and unit-tested.
 */
@Component
public class RestrictedSessionFilter extends OncePerRequestFilter implements SecurityChainFilter {

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {

    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth != null && auth.getPrincipal() instanceof CargemPrincipal principal) {
      String restriction = principal.restriction();
      if (restriction != null && !RestrictionPolicy.allows(restriction, request.getRequestURI())) {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/problem+json");
        response
            .getWriter()
            .write(
                """
                {"type":"https://cargem.local/problems/restricted-session","title":"Restricted Session",\
                "status":403,"code":"RESTRICTED_SESSION","detail":"Complete the required account step first."}\
                """);
        return;
      }
    }
    chain.doFilter(request, response);
  }

  @Override
  protected boolean shouldNotFilterAsyncDispatch() {
    return true;
  }
}
