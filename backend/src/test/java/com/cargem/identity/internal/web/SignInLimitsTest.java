package com.cargem.identity.internal.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.cargem.identity.internal.security.CargemPrincipal;
import com.cargem.identity.internal.service.AccountRecoveryService;
import com.cargem.identity.internal.service.AuthenticationService;
import com.cargem.identity.internal.service.PasswordService;
import com.cargem.identity.internal.service.UserAdminService;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import com.cargem.platform.config.CargemProperties;
import com.cargem.platform.internal.service.RateLimitService;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;

/** Limits on signing in and asking for a reset: by account, with a higher one by address. */
@Tag("security")
class SignInLimitsTest {

  private static final String OFFICE = "203.0.113.9";
  private static final String RIGHT = "the-right-password";
  private static final int WRONG_PER_ADDRESS = 30;
  private static final int RESETS_PER_ADDRESS = 20;
  private static final int RESETS_PER_ACCOUNT = 3;

  private final AuthenticationService signIn = mock(AuthenticationService.class);
  private final PasswordService passwords = mock(PasswordService.class);
  private AuthController controller;

  @BeforeEach
  void setUp() {
    CargemProperties.Security security =
        new CargemProperties.Security(
            null,
            null,
            new CargemProperties.Login(5, 15),
            new CargemProperties.RateLimit(
                WRONG_PER_ADDRESS, RESETS_PER_ADDRESS, RESETS_PER_ACCOUNT),
            null);
    controller =
        new AuthController(
            signIn,
            passwords,
            mock(UserAdminService.class),
            mock(AccountRecoveryService.class),
            new RateLimitService(),
            new CargemProperties(security, null, null, null, null));

    CargemPrincipal person =
        new CargemPrincipal(
            1, "p", "sam", null, "hash", "Sam", "Seller", "ACTIVE", 1, true, 1, Set.of(), null);
    when(signIn.idleTimeout()).thenReturn(Duration.ofMinutes(30));
    when(signIn.authenticate(any(), any(), any(), any(), any()))
        .thenThrow(new DomainException(ErrorCode.INVALID_CREDENTIALS));
    doReturn(new AuthenticationService.AuthenticatedUser(person, Instant.now()))
        .when(signIn)
        .authenticate(any(), eq(RIGHT), any(), any(), any());
  }

  @AfterEach
  void signOut() {
    SecurityContextHolder.clearContext();
  }

  @Test
  @DisplayName("an office behind one address can all sign in at once: right sign-ins don't count")
  void rightSignInsDoNotCount() {
    for (int i = 0; i < WRONG_PER_ADDRESS * 2; i++) {
      assertThat(signIn("person" + i, RIGHT, OFFICE)).isNull();
    }
    for (int i = 0; i < 20; i++) {
      assertThat(signIn("sam", RIGHT, OFFICE)).isNull();
    }
  }

  @Test
  @DisplayName("wrong sign-ins from one address stop at the limit, whatever names are tried")
  void wrongSignInsByAddress() {
    for (int i = 0; i < WRONG_PER_ADDRESS; i++) {
      assertThat(signIn("guess" + i, "wrong", OFFICE)).isEqualTo(ErrorCode.INVALID_CREDENTIALS);
    }
    assertThat(signIn("another", "wrong", OFFICE)).isEqualTo(ErrorCode.RATE_LIMITED);
    assertThat(signIn("another", "wrong", "198.51.100.7"))
        .as("somebody at another address isn't affected")
        .isEqualTo(ErrorCode.INVALID_CREDENTIALS);
  }

  @Test
  @DisplayName("a right sign-in doesn't clear what its address has guessed at other accounts")
  void aRightSignInDoesNotClearTheAddress() {
    for (int i = 0; i < WRONG_PER_ADDRESS; i++) {
      signIn("guess" + i, "wrong", OFFICE);
      if (i < WRONG_PER_ADDRESS - 1) {
        assertThat(signIn("sam", RIGHT, OFFICE)).isNull();
      }
    }
    assertThat(signIn("another", "wrong", OFFICE)).isEqualTo(ErrorCode.RATE_LIMITED);
  }

  @Test
  @DisplayName("wrong passwords for one account are counted together, from whatever address")
  void wrongSignInsByAccount() {
    for (int i = 0; i < 10; i++) {
      assertThat(signIn(i % 2 == 0 ? "sam" : " SAM ", "wrong", "192.0.2." + i))
          .isEqualTo(ErrorCode.INVALID_CREDENTIALS);
    }
    assertThat(signIn("sam", "wrong", "198.51.100.7")).isEqualTo(ErrorCode.RATE_LIMITED);
    assertThat(signIn("kim", "wrong", "198.51.100.7")).isEqualTo(ErrorCode.INVALID_CREDENTIALS);
  }

  @Test
  @DisplayName("signing in clears the wrong passwords typed before it")
  void aRightSignInClearsTheAccount() {
    for (int round = 0; round < 3; round++) {
      for (int i = 0; i < 9; i++) {
        assertThat(signIn("sam", "wrong", "192.0.2." + (round * 10 + i)))
            .isEqualTo(ErrorCode.INVALID_CREDENTIALS);
      }
      assertThat(signIn("sam", RIGHT, OFFICE)).isNull();
    }
  }

  @Test
  @DisplayName("resets are counted by account, known or not, from whatever address")
  void resetsByAccount() {
    for (int i = 0; i < RESETS_PER_ACCOUNT; i++) {
      assertThat(askReset(i == 0 ? "Sam@example.test" : "sam@example.test", "192.0.2." + i))
          .isNull();
    }
    assertThat(askReset("sam@example.test", OFFICE)).isEqualTo(ErrorCode.RATE_LIMITED);
    verify(passwords, never()).requestReset(any(), eq(OFFICE));
    assertThat(askReset("kim@example.test", OFFICE)).isNull();
  }

  @Test
  @DisplayName("an office can ask for more resets than one person")
  void resetsByAddress() {
    for (int i = 0; i < RESETS_PER_ADDRESS; i++) {
      assertThat(askReset("person" + i, OFFICE)).isNull();
    }
    assertThat(askReset("one-more", OFFICE)).isEqualTo(ErrorCode.RATE_LIMITED);
    assertThat(askReset("one-more", "198.51.100.7")).isNull();
  }

  /** Null when it went through, else why not. */
  private ErrorCode signIn(String identifier, String password, String address) {
    return refusal(
        () ->
            controller.login(
                new AuthController.LoginRequest(identifier, password, null), from(address)));
  }

  private ErrorCode askReset(String identifier, String address) {
    return refusal(
        () ->
            controller.forgotPassword(
                new AuthController.ForgotPasswordRequest(identifier), from(address)));
  }

  private static ErrorCode refusal(Runnable request) {
    try {
      request.run();
      return null;
    } catch (DomainException refused) {
      return refused.errorCode();
    }
  }

  private static MockHttpServletRequest from(String address) {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setRemoteAddr(address);
    return request;
  }
}
