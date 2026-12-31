package com.cargem.identity.internal.web;

import com.cargem.identity.api.AuthDtos;
import com.cargem.identity.internal.security.CargemPrincipal;
import com.cargem.identity.internal.service.AccountRecoveryService;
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
  private final AccountRecoveryService recoveryService;
  private final RateLimitService rateLimit;
  private final CargemProperties properties;

  public AuthController(
      AuthenticationService authService,
      PasswordService passwordService,
      UserAdminService userAdminService,
      AccountRecoveryService recoveryService,
      RateLimitService rateLimit,
      CargemProperties properties) {
    this.authService = authService;
    this.passwordService = passwordService;
    this.userAdminService = userAdminService;
    this.recoveryService = recoveryService;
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
    String byAddress = "login:ip:" + ip;
    String byAccount = "login:identifier:" + normalised(request.identifier());

    // Throttle before touching the database or the hash function. A right sign-in is given back
    // below, so only wrong ones add up and an office can sign in at nine o'clock (ADR-164).
    rateLimit.check(
        byAddress, properties.security().rateLimit().loginPerMinutePerIp(), Duration.ofMinutes(1));
    rateLimit.check(
        byAccount, properties.security().login().maxFailures() * 2, Duration.ofMinutes(5));

    AuthenticationService.AuthenticatedUser authenticated =
        authService.authenticate(
            request.identifier(),
            request.password(),
            request.totpCode(),
            ip,
            servletRequest.getHeader("User-Agent"));

    // One hit only for the address: clearing it would let anyone with an account of their own guess
    // on at other people's.
    rateLimit.giveBack(byAddress);
    rateLimit.reset(byAccount);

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
            principal.restriction(),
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

  /**
   * Always 202, whatever the address. See {@link PasswordService#requestReset}. The limit counts
   * what was typed, known or not, so being limited says nothing about an account either.
   */
  @PostMapping("/forgot-password")
  public ResponseEntity<Void> forgotPassword(
      @Valid @RequestBody ForgotPasswordRequest request, HttpServletRequest servletRequest) {
    CargemProperties.RateLimit limits = properties.security().rateLimit();
    rateLimit.check(
        "forgot:ip:" + clientIp(servletRequest),
        limits.forgotPasswordPerHourPerIp(),
        Duration.ofHours(1));
    rateLimit.check(
        "forgot:identifier:" + normalised(request.identifier()),
        limits.forgotPasswordPerHourPerAccount(),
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

  /**
   * EP-AUTH-015: set, change or remove one's own email. Not in any restricted allow-list, so only a
   * full session reaches it. The session's principal is rebuilt so /auth/me shows the new address.
   */
  @PostMapping("/me/email")
  public AuthDtos.MeResponse changeOwnEmail(
      @Valid @RequestBody ChangeEmailRequest request, HttpServletRequest servletRequest) {
    CargemPrincipal principal = requirePrincipal();
    var user =
        passwordService.changeOwnEmail(
            principal.userId(), request.currentPassword(), request.email());
    CargemPrincipal refreshed = authService.refreshed(user, principal);
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(
        UsernamePasswordAuthenticationToken.authenticated(
            refreshed, null, refreshed.getAuthorities()));
    SecurityContextHolder.setContext(context);
    HttpSession session = servletRequest.getSession(false);
    if (session != null) {
      session.setAttribute(
          HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
    }
    return me(servletRequest);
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

  // --- Second factor: self-service enrolment ---------------------------------

  /**
   * Starts enrolment for the signed-in user. Returns the secret and provisioning URI exactly once.
   * Reachable from a restricted session, because enrolling is how the restriction is cleared.
   */
  @PostMapping("/totp/enrol")
  public AuthDtos.TotpEnrolmentResponse enrolTotp() {
    return recoveryService.beginTotpEnrolment(requirePrincipal().userId());
  }

  /**
   * Confirms enrolment with one valid code. Confirmation bumps the security version, so every
   * session — including this one — is invalidated: the user signs in again, now with the second
   * factor.
   */
  @PostMapping("/totp/confirm")
  public ResponseEntity<Void> confirmTotp(@Valid @RequestBody TotpCodeRequest request) {
    recoveryService.confirmTotpEnrolment(requirePrincipal().userId(), request.code());
    return ResponseEntity.noContent().build();
  }

  // --- Administrator-assisted recovery --------------------------------------

  /**
   * Issues a temporary credential. Returned once in this response and never again: it is the
   * out-of-band channel an administrator uses when the user has no email address.
   *
   * <p>Response bodies on this endpoint must never be logged. It contains a live credential.
   */
  @PostMapping("/users/{id}/temporary-password")
  @org.springframework.security.access.prepost.PreAuthorize(
      "hasAuthority('" + com.cargem.identity.api.Permissions.USERS_MANAGE + "')")
  public AuthDtos.TemporaryPasswordResponse issueTemporaryPassword(
      @PathVariable long id, @RequestBody(required = false) RecoveryReasonRequest request) {
    String reason = request == null || request.reason() == null ? "unspecified" : request.reason();
    return recoveryService.issueTemporaryPassword(id, reason);
  }

  /** Administrator-authorised second-factor reset. The user must re-enrol at the next sign-in. */
  @PostMapping("/users/{id}/totp-reset")
  @org.springframework.security.access.prepost.PreAuthorize(
      "hasAuthority('" + com.cargem.identity.api.Permissions.USERS_MANAGE + "')")
  public ResponseEntity<Void> resetTotp(
      @PathVariable long id, @RequestBody(required = false) RecoveryReasonRequest request) {
    String reason = request == null || request.reason() == null ? "unspecified" : request.reason();
    recoveryService.resetTotp(id, reason);
    return ResponseEntity.noContent().build();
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

  /** The username or email as the look-up reads it, so a limit can't be widened by its spelling. */
  private static String normalised(String identifier) {
    return identifier.trim().toLowerCase();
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
      @NotBlank @Size(max = 254) String identifier,
      @NotBlank String password,
      @Size(max = 10) String totpCode) {}

  /** A 6-digit authenticator code. */
  public record TotpCodeRequest(@NotBlank @Size(min = 6, max = 10) String code) {}

  /** Why an administrator is acting. Recorded in the audit trail; never used for authorisation. */
  public record RecoveryReasonRequest(@Size(max = 255) String reason) {}

  /**
   * Reset request. Accepts a username or an address. The response is identical in every case, so
   * neither the existence of an account nor the absence of an address on it is disclosed.
   */
  public record ForgotPasswordRequest(@NotBlank @Size(max = 254) String identifier) {}

  public record SetPasswordRequest(
      @NotBlank String token, @NotBlank @Size(max = 128) String newPassword) {}

  public record ChangeEmailRequest(
      @jakarta.validation.constraints.Email @Size(max = 254) String email,
      @NotBlank String currentPassword) {}

  public record ChangePasswordRequest(
      @NotBlank String currentPassword, @NotBlank @Size(max = 128) String newPassword) {}
}
