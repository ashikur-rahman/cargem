package com.cargem.identity.api;

import java.util.List;

/** Response shapes for authentication and identity endpoints (EP-AUTH-001, EP-AUTH-004). */
public final class AuthDtos {

  public record LoginRequest(String email, String password) {}

  public record UserSummary(
      long id,
      String publicId,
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
