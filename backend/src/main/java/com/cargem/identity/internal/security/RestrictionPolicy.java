package com.cargem.identity.internal.security;

import java.util.List;
import java.util.Set;

/**
 * What a restricted session is allowed to call.
 *
 * <p>A user who signed in with a temporary password, or who has not yet enrolled a second factor,
 * gets a real session but one that can only reach the endpoints needed to fix that. Enforcing it in
 * a filter rather than in each controller means a new endpoint is denied by default — the safe
 * direction — instead of being reachable because someone forgot to add a check.
 *
 * <p>Pure and unit-tested: an allow-list that is wrong is either a lockout or a bypass.
 */
public final class RestrictionPolicy {

  /** Authority prefixes carried by a restricted session. */
  public static final String RESTRICTED_PREFIX = "cargem:restricted:";

  public static final String MUST_CHANGE_PASSWORD = RESTRICTED_PREFIX + "password";
  public static final String MUST_ENROL_TOTP = RESTRICTED_PREFIX + "totp";

  /** Reachable whatever the restriction: enough to identify, to leave, and to fix the problem. */
  private static final List<String> ALWAYS =
      List.of("/api/v1/auth/logout", "/api/v1/auth/me", "/api/v1/auth/csrf");

  private static final Set<String> PASSWORD_ALLOWED =
      Set.of(
          "/api/v1/auth/change-password", "/api/v1/auth/totp/enrol", "/api/v1/auth/totp/confirm");

  private static final Set<String> TOTP_ALLOWED =
      Set.of("/api/v1/auth/totp/enrol", "/api/v1/auth/totp/confirm");

  private RestrictionPolicy() {}

  /**
   * True when a restricted principal may make this request. An unrestricted principal is not asked.
   */
  public static boolean allows(String restriction, String path) {
    if (restriction == null) {
      return true;
    }
    if (ALWAYS.contains(path)) {
      return true;
    }
    return switch (restriction) {
      case MUST_CHANGE_PASSWORD -> PASSWORD_ALLOWED.contains(path);
      case MUST_ENROL_TOTP -> TOTP_ALLOWED.contains(path);
      default -> false;
    };
  }

  /** The restriction a principal carries, or null. */
  public static String of(
      java.util.Collection<? extends org.springframework.security.core.GrantedAuthority>
          authorities) {
    for (var authority : authorities) {
      String value = authority.getAuthority();
      if (value.startsWith(RESTRICTED_PREFIX)) {
        return value;
      }
    }
    return null;
  }
}
