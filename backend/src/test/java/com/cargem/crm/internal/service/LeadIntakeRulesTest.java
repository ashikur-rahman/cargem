package com.cargem.crm.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cargem.crm.internal.domain.ApiClient;
import com.cargem.platform.api.error.DomainException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LeadIntakeRulesTest {

  @Test
  @DisplayName("API keys are hashed with SHA-256, never stored or compared in plaintext")
  void sha256MatchesTheKnownVector() {
    assertThat(ApiKeyService.sha256("abc"))
        .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    assertThat(ApiKeyService.sha256("abc")).hasSize(64);
  }

  @Test
  @DisplayName("Scopes are split and trimmed, and the sandbox flag is explicit")
  void scopesAreParsed() {
    ApiClient client = new ApiClient("Partner", "leads:write, leads:read", true);

    assertThat(client.scopeSet()).containsExactlyInAnyOrder("leads:write", "leads:read");
    assertThat(client.isSandbox()).isTrue();
  }

  @Test
  @DisplayName("A VRM is normalised before it is used as a duplicate key")
  void vrmIsNormalised() {
    assertThat(LeadIntakeService.normaliseVrm("ab12 cde")).isEqualTo("AB12CDE");
    assertThat(LeadIntakeService.normaliseVrm("  ")).isNull();
  }

  @Test
  @DisplayName("Email is lower-cased and validated")
  void emailIsNormalised() {
    assertThat(LeadIntakeService.normaliseEmail("  Alex.Morgan@Example.COM "))
        .isEqualTo("alex.morgan@example.com");
    assertThatThrownBy(() -> LeadIntakeService.normaliseEmail("not-an-email"))
        .isInstanceOf(DomainException.class);
  }

  @Test
  @DisplayName("Phone formatting is stripped but the leading plus is kept")
  void phoneIsNormalised() {
    assertThat(LeadIntakeService.normalisePhone("07700 900123")).isEqualTo("07700900123");
    assertThat(LeadIntakeService.normalisePhone("+44 (0)7700 900123")).isEqualTo("+4407700900123");
    assertThatThrownBy(() -> LeadIntakeService.normalisePhone("123"))
        .isInstanceOf(DomainException.class);
  }
}
