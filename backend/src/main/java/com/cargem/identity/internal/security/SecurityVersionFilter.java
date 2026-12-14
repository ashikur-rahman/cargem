package com.cargem.identity.internal.security;

import com.cargem.identity.internal.repo.MembershipRepository;
import com.cargem.identity.internal.repo.UserAccountRepository;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Rejects a session whose user has changed since it was established.
 *
 * <p>Deleting sessions on a role change handles the common case, but a request already in flight —
 * or one served by a second thread — could still carry a stale authority set. This filter compares
 * the session's {@code securityVersion} with the database value (cached for at most 30 seconds) and
 * refuses the request when they differ, so a revoked privilege stops working within half a minute
 * even if the session row survived.
 */
@Component
public class SecurityVersionFilter extends OncePerRequestFilter
    implements com.cargem.platform.api.security.SecurityChainFilter {

  private static final Duration CACHE_TTL = Duration.ofSeconds(30);

  private final UserAccountRepository users;
  private final MembershipRepository memberships;
  private final Cache<CacheKey, VersionState> cache;

  public SecurityVersionFilter(UserAccountRepository users, MembershipRepository memberships) {
    this.users = users;
    this.memberships = memberships;
    this.cache = Caffeine.newBuilder().expireAfterWrite(CACHE_TTL).maximumSize(10_000).build();
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth != null && auth.getPrincipal() instanceof CargemPrincipal principal) {
      VersionState state =
          cache.get(
              // Keyed by identity, not just the surrogate id. A cached entry that outlives the row
              // it describes — after a restore, a hard delete, or an id reuse — would otherwise
              // authorise or reject the wrong person. The username is part of the key so a recycled
              // id cannot be served a stale state. It is never null, unlike an email address.
              new CacheKey(
                  principal.userId(),
                  principal.username(),
                  principal.securityVersion(),
                  principal.dealershipId()),
              key ->
                  users
                      .findById(key.userId())
                      .filter(
                          u -> !u.isDeleted() && u.getUsername().equalsIgnoreCase(key.username()))
                      .map(
                          u ->
                              new VersionState(
                                  u.getSecurityVersion(),
                                  u.getStatus().name(),
                                  admitted(u.getId(), key.dealershipId())))
                      .orElse(new VersionState(-1, "GONE", false)));
      boolean stale =
          state.securityVersion() != principal.securityVersion()
              || !"ACTIVE".equals(state.status())
              || !state.admitted();
      if (stale) {
        SecurityContextHolder.clearContext();
        request.getSession(false);
        if (request.getSession(false) != null) {
          request.getSession(false).invalidate();
        }
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/problem+json");
        response
            .getWriter()
            .write(
                """
                {"type":"https://cargem.local/problems/session-revoked","title":"Session Revoked",\
                "status":401,"code":"SESSION_REVOKED","detail":"Your session is no longer valid."}\
                """);
        return;
      }
    }
    chain.doFilter(request, response);
  }

  /**
   * The session's dealership must still be the user's live membership, ACTIVE, in an active
   * dealership (design §2 rule 4). Read with the version, so a membership suspended or a dealership
   * deactivated outside the application still ends the session within the cache window.
   */
  private boolean admitted(long userId, long dealershipId) {
    return memberships
        .findLive(userId)
        .filter(m -> m.dealershipId() == dealershipId)
        .map(MembershipRepository.LiveMembership::admits)
        .orElse(false);
  }

  /** Evict immediately when the application changes a user's privileges. */
  public void invalidate(long userId) {
    cache.asMap().keySet().removeIf(key -> key.userId() == userId);
  }

  /**
   * Cache identity.
   *
   * <p>The session's own {@code securityVersion} is part of the key, so a request carrying an
   * outdated principal never reads a state cached for the current one; it misses and re-reads the
   * database, which is exactly when the stale-authority check must be authoritative.
   */
  private record CacheKey(long userId, String username, long securityVersion, long dealershipId) {}

  /**
   * Prevent Spring Boot from also registering this filter as a plain servlet filter. It must run
   * exactly once, inside the security chain, where a principal has been established.
   */
  @Override
  protected boolean shouldNotFilterAsyncDispatch() {
    return true;
  }

  public record VersionState(long securityVersion, String status, boolean admitted) {}
}
