package com.cargem.identity.api;

import java.util.List;

/** Response shapes for authentication and identity endpoints (EP-AUTH-001, EP-AUTH-004). */
public final class AuthDtos {

  /**
   * Sign-in payload. {@code identifier} is the company username or, for accounts that have one, an
   * email address. The database forbids a username containing {@code @}, so the two namespaces are
   * disjoint and resolution has no ambiguity.
   */
  public record LoginRequest(String identifier, String password) {}

  /** {@code email} is nullable: a staff member may have no personal address. */
  public record UserSummary(
      long id,
      String publicId,
      String username,
      String email,
      String firstName,
      String lastName,
      String status,
      boolean mustChangePassword) {}

  public record MeResponse(
      UserSummary user,
      List<String> roles,
      List<String> permissions,
      java.time.Instant lastLoginAt,
      java.time.Instant sessionExpiresAt) {}

  public record LoginResponse(
      UserSummary user,
      List<String> roles,
      List<String> permissions,
      java.time.Instant expiresAt) {}

  public record CsrfResponse(String token, String headerName) {}

  private AuthDtos() {}
}
