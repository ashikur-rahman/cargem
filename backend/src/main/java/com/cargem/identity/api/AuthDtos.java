package com.cargem.identity.api;

import java.util.List;

/** Response shapes for authentication and identity endpoints (EP-AUTH-001, EP-AUTH-004). */
public final class AuthDtos {

  /**
   * Sign-in payload. {@code identifier} is the company username or, for accounts that have one, an
   * email address. {@code totpCode} is the 6-digit authenticator code, required once enrolled.
   *
   * <p>There is deliberately no separate "TOTP required" response: a missing or wrong code fails
   * with the same uniform error as a wrong password, so the endpoint cannot be used to confirm a
   * password.
   */
  public record LoginRequest(String identifier, String password, String totpCode) {}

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

  /**
   * {@code restriction} is null for a full session, or one of {@code cargem:restricted:password} /
   * {@code cargem:restricted:totp} when the session exists only to replace a temporary password or
   * to enrol a second factor.
   */
  public record MeResponse(
      UserSummary user,
      List<String> roles,
      List<String> permissions,
      String restriction,
      java.time.Instant lastLoginAt,
      java.time.Instant sessionExpiresAt) {}

  public record LoginResponse(
      UserSummary user,
      List<String> roles,
      List<String> permissions,
      String restriction,
      java.time.Instant expiresAt) {}

  /** One-time enrolment material. Returned once; never re-readable. */
  public record TotpEnrolmentResponse(String secret, String otpauthUri) {}

  /**
   * An administrator-issued temporary credential. Returned exactly once, in this response, to the
   * administrator who issued it. It is never emailed, never logged and never retrievable again.
   */
  public record TemporaryPasswordResponse(String temporaryPassword, java.time.Instant expiresAt) {}

  public record CsrfResponse(String token, String headerName) {}

  private AuthDtos() {}
}
