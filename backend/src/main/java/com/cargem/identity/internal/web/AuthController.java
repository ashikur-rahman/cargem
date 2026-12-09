package com.cargem.identity.internal.web;

import com.cargem.identity.api.AuthDtos;
import com.cargem.identity.internal.security.CargemPrincipal;
import com.cargem.identity.internal.service.AuthenticationService;
import com.cargem.identity.internal.service.PasswordService;
import com.cargem.identity.internal.service.UserAdminService;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import com.cargem.platform.config.CargemProperties;
import com.cargem.platform.internal.service.RateLimitService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Authentication endpoints (EP-AUTH-001 … EP-AUTH-010).
 *
 * <p>Login sets the security context explicitly rather than relying on a form-login filter, so the
 * session identifier is rotated on success (fixation protection) and the response carries the
 * user's permissions in one round trip.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

  private final AuthenticationService authService;
  private final PasswordService passwordService;
  private final UserAdminService userAdminService;
  private final RateLimitService rateLimit;
  private final CargemProperties properties;

  public AuthController(
      AuthenticationService authService,
      PasswordService passwordService,
      UserAdminService userAdminService,
      RateLimitService rateLimit,
      CargemProperties properties) {
    this.authService = authService;
    this.passwordService = passwordService;
    this.userAdminService = userAdminService;
    this.rateLimit = rateLimit;
    this.properties = properties;
  }

  @GetMapping("/csrf")
  public AuthDtos.CsrfResponse csrf(org.springframework.security.web.csrf.CsrfToken token) {
    return new AuthDtos.CsrfResponse(token.getToken(), token.getHeaderName());
  }

  @PostMapping("/login")
  public ResponseEntity<AuthDtos.LoginResponse> login(
      @Valid @RequestBody LoginRequest request, HttpServletRequest servletRequest) {

    String ip = clientIp(servletRequest);

    // Throttle before touching the database or the hash function.
    rateLimit.check(
        "login:ip:" + ip,
        properties.security().rateLimit().loginPerMinutePerIp(),
        Duration.ofMinutes(1));
    rateLimit.check(
        "login:identifier:" + request.identifier().trim().toLowerCase(),
        properties.security().login().maxFailures() * 2,
        Duration.ofMinutes(5));

    AuthenticationService.AuthenticatedUser authenticated =
        authService.authenticate(
            request.identifier(), request.password(), ip, servletRequest.getHeader("User-Agent"));

    // Rotate the session id: authenticate into a brand-new session, never reuse the anonymous one.
    HttpSession oldSession = servletRequest.getSession(false);
    if (oldSession != null) {
      oldSession.invalidate();
    }
    HttpSession session = servletRequest.getSession(true);

    CargemPrincipal principal = authenticated.principal();
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(
        UsernamePasswordAuthenticationToken.authenticated(
            principal, null, principal.getAuthorities()));
    SecurityContextHolder.setContext(context);
    session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);

    Duration idle = authService.idleTimeout();
    Instant expiresAt = Instant.now().plus(idle);

    return ResponseEntity.ok(
        new AuthDtos.LoginResponse(
            summary(principal),
            List.copyOf(principal.sortedPermissions()),
            principal.sortedPermissions(),
            expiresAt));
  }

  @PostMapping("/logout")
  public ResponseEntity<Void> logout(HttpServletRequest request) {
    HttpSession session = request.getSession(false);
    if (session != null) {
      session.invalidate();
    }
    SecurityContextHolder.clearContext();
    return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
  }

  @GetMapping("/me")
  public AuthDtos.MeResponse me(HttpServletRequest request) {
    CargemPrincipal principal = requirePrincipal();
    HttpSession session = request.getSession(false);
    Instant expiry =
        session == null
            ? null
            : Instant.ofEpochMilli(session.getLastAccessedTime())
                .plus(Duration.ofSeconds(session.getMaxInactiveInterval()));
    return authService.describeCurrentUser(principal, expiry);
  }

  /** Always 202, whatever the address. See {@link PasswordService#requestReset}. */
  @PostMapping("/forgot-password")
  public ResponseEntity<Void> forgotPassword(
      @Valid @RequestBody ForgotPasswordRequest request, HttpServletRequest servletRequest) {
    rateLimit.check(
        "forgot:ip:" + clientIp(servletRequest),
        properties.security().rateLimit().forgotPasswordPerHourPerIp(),
        Duration.ofHours(1));
    passwordService.requestReset(request.identifier(), clientIp(servletRequest));
    return ResponseEntity.accepted().build();
  }

  @PostMapping("/reset-password")
  public ResponseEntity<Void> resetPassword(@Valid @RequestBody SetPasswordRequest request) {
    passwordService.completeReset(request.token(), request.newPassword());
    return ResponseEntity.noContent().build();
  }

  @PostMapping("/accept-invitation")
  public ResponseEntity<Void> acceptInvitation(@Valid @RequestBody SetPasswordRequest request) {
    passwordService.acceptInvitation(request.token(), request.newPassword());
    return ResponseEntity.noContent().build();
  }

  @PostMapping("/change-password")
  public ResponseEntity<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
    CargemPrincipal principal = requirePrincipal();
    passwordService.changePassword(
        principal.userId(), request.currentPassword(), request.newPassword());
    return ResponseEntity.noContent().build();
  }

  /**
   * Re-send an invitation. Deliberately an admin action: an invited user who has never signed in
   * cannot authenticate to ask for one themselves.
   */
  @PostMapping("/users/{id}/invitation")
  @org.springframework.security.access.prepost.PreAuthorize(
      "hasAuthority('" + com.cargem.identity.api.Permissions.USERS_MANAGE + "')")
  public ResponseEntity<Void> sendInvitation(
      @PathVariable long id, HttpServletRequest servletRequest) {
    passwordService.invite(id, clientIp(servletRequest));
    return ResponseEntity.accepted().build();
  }

  @PostMapping("/users/{id}/password-reset")
  @org.springframework.security.access.prepost.PreAuthorize(
      "hasAuthority('" + com.cargem.identity.api.Permissions.USERS_MANAGE + "')")
  public ResponseEntity<Void> adminPasswordReset(
      @PathVariable long id, HttpServletRequest servletRequest) {
    // A reset for someone else is indistinguishable from them requesting it themselves.
    passwordService.inviteOrResetForAdmin(id, clientIp(servletRequest));
    return ResponseEntity.accepted().build();
  }

  // --- helpers -------------------------------------------------------------

  private static CargemPrincipal requirePrincipal() {
    var authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null || !(authentication.getPrincipal() instanceof CargemPrincipal p)) {
      throw new DomainException(ErrorCode.UNAUTHENTICATED);
    }
    return p;
  }

  private static AuthDtos.UserSummary summary(CargemPrincipal p) {
    return new AuthDtos.UserSummary(
        p.userId(),
        p.publicId(),
        p.username(),
        p.email(),
        p.firstName(),
        p.lastName(),
        p.status(),
        false);
  }

  static String clientIp(HttpServletRequest request) {
    // Caddy overwrites X-Forwarded-For; Spring exposes the resolved value.
    String forwarded = request.getHeader("X-Forwarded-For");
    if (forwarded != null && !forwarded.isBlank()) {
      int comma = forwarded.indexOf(',');
      return comma > 0 ? forwarded.substring(0, comma).trim() : forwarded.trim();
    }
    return request.getRemoteAddr();
  }

  /**
   * Login payload. Validated here so a blank field becomes a 422, not an auth attempt.
   *
   * <p>{@code identifier} is a username or an email address. It is deliberately not annotated
   * {@code @Email}: requiring an address here is precisely what the username model removes.
   */
  public record LoginRequest(
      @NotBlank @Size(max = 254) String identifier, @NotBlank String password) {}

  /**
   * Reset request. Accepts a username or an address. The response is identical in every case, so
   * neither the existence of an account nor the absence of an address on it is disclosed.
   */
  public record ForgotPasswordRequest(@NotBlank @Size(max = 254) String identifier) {}

  public record SetPasswordRequest(
      @NotBlank String token, @NotBlank @Size(max = 128) String newPassword) {}

  public record ChangePasswordRequest(
      @NotBlank String currentPassword, @NotBlank @Size(max = 128) String newPassword) {}
}
