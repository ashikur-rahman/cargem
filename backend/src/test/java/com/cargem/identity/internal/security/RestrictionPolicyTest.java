package com.cargem.identity.internal.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The restricted-session allow-list.
 *
 * <p>An allow-list that is wrong is either a lockout or a bypass, and both are silent. The default
 * is denial, so a newly added endpoint is protected without anyone remembering to protect it.
 */
class RestrictionPolicyTest {

  @Test
  @DisplayName("an unrestricted session may call anything")
  void unrestricted() {
    assertThat(RestrictionPolicy.allows(null, "/api/v1/vehicles")).isTrue();
    assertThat(RestrictionPolicy.allows(null, "/api/v1/users")).isTrue();
  }

  @Test
  @DisplayName("a password-restricted session may change the password and enrol a factor")
  void passwordRestriction() {
    assertThat(
            RestrictionPolicy.allows(
                RestrictionPolicy.MUST_CHANGE_PASSWORD, "/api/v1/auth/change-password"))
        .isTrue();
    assertThat(
            RestrictionPolicy.allows(
                RestrictionPolicy.MUST_CHANGE_PASSWORD, "/api/v1/auth/totp/enrol"))
        .isTrue();
    assertThat(
            RestrictionPolicy.allows(
                RestrictionPolicy.MUST_CHANGE_PASSWORD, "/api/v1/auth/totp/confirm"))
        .isTrue();
  }

  @Test
  @DisplayName("a password-restricted session cannot reach business endpoints")
  void passwordRestrictionBlocksBusiness() {
    assertThat(RestrictionPolicy.allows(RestrictionPolicy.MUST_CHANGE_PASSWORD, "/api/v1/users"))
        .isFalse();
    assertThat(RestrictionPolicy.allows(RestrictionPolicy.MUST_CHANGE_PASSWORD, "/api/v1/vehicles"))
        .isFalse();
    assertThat(RestrictionPolicy.allows(RestrictionPolicy.MUST_CHANGE_PASSWORD, "/api/v1/settings"))
        .isFalse();
  }

  @Test
  @DisplayName("a TOTP-restricted session may enrol, but not change the password")
  void totpRestriction() {
    assertThat(
            RestrictionPolicy.allows(RestrictionPolicy.MUST_ENROL_TOTP, "/api/v1/auth/totp/enrol"))
        .isTrue();
    assertThat(
            RestrictionPolicy.allows(
                RestrictionPolicy.MUST_ENROL_TOTP, "/api/v1/auth/totp/confirm"))
        .isTrue();
    assertThat(
            RestrictionPolicy.allows(
                RestrictionPolicy.MUST_ENROL_TOTP, "/api/v1/auth/change-password"))
        .isFalse();
    assertThat(RestrictionPolicy.allows(RestrictionPolicy.MUST_ENROL_TOTP, "/api/v1/vehicles"))
        .isFalse();
  }

  @Test
  @DisplayName("leaving and identifying are always allowed, so a restriction cannot trap a session")
  void alwaysAllowed() {
    for (String path :
        new String[] {"/api/v1/auth/logout", "/api/v1/auth/me", "/api/v1/auth/csrf"}) {
      assertThat(RestrictionPolicy.allows(RestrictionPolicy.MUST_ENROL_TOTP, path))
          .as(path)
          .isTrue();
      assertThat(RestrictionPolicy.allows(RestrictionPolicy.MUST_CHANGE_PASSWORD, path))
          .as(path)
          .isTrue();
    }
  }

  @Test
  @DisplayName("an unknown restriction denies everything except leaving")
  void unknownRestrictionFailsClosed() {
    assertThat(RestrictionPolicy.allows("cargem:restricted:something-new", "/api/v1/vehicles"))
        .isFalse();
    assertThat(RestrictionPolicy.allows("cargem:restricted:something-new", "/api/v1/auth/logout"))
        .isTrue();
  }

  @Test
  @DisplayName("the restriction is discoverable from the granted authorities")
  void findsRestrictionAuthority() {
    var authorities =
        java.util.List.of(
            new org.springframework.security.core.authority.SimpleGrantedAuthority(
                "inventory.view"),
            new org.springframework.security.core.authority.SimpleGrantedAuthority(
                RestrictionPolicy.MUST_ENROL_TOTP));
    assertThat(RestrictionPolicy.of(authorities)).isEqualTo(RestrictionPolicy.MUST_ENROL_TOTP);
    assertThat(RestrictionPolicy.of(java.util.List.of())).isNull();
  }
}
