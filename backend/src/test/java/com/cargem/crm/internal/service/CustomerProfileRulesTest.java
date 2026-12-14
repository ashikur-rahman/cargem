package com.cargem.crm.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cargem.platform.api.error.DomainException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CustomerProfileRulesTest {

  @Test
  @DisplayName("The customer type defaults to INDIVIDUAL and rejects anything else")
  void customerTypeIsConstrained() {
    assertThat(CustomerProfileService.normaliseType(null)).isEqualTo("INDIVIDUAL");
    assertThat(CustomerProfileService.normaliseType(" trade ")).isEqualTo("TRADE");
    assertThatThrownBy(() -> CustomerProfileService.normaliseType("COMPANY"))
        .isInstanceOf(DomainException.class);
  }

  @Test
  @DisplayName("Country defaults to GB and must be a two-letter code")
  void countryIsIso() {
    assertThat(CustomerProfileService.normaliseCountry(null)).isEqualTo("GB");
    assertThat(CustomerProfileService.normaliseCountry(" gb ")).isEqualTo("GB");
    assertThatThrownBy(() -> CustomerProfileService.normaliseCountry("United Kingdom"))
        .isInstanceOf(DomainException.class);
  }

  @Test
  @DisplayName("A VRM is normalised and a malformed one is refused")
  void vrmIsNormalised() {
    assertThat(CustomerProfileService.normaliseVrm("ab12 cde")).isEqualTo("AB12CDE");
    assertThat(CustomerProfileService.normaliseVrm(" ")).isNull();
    assertThatThrownBy(() -> CustomerProfileService.normaliseVrm("A"))
        .isInstanceOf(DomainException.class);
  }

  @Test
  @DisplayName("Email and phone are normalised, and invalid values are refused")
  void contactValuesAreNormalised() {
    assertThat(CustomerProfileService.normaliseEmail(" A@B.COM ")).isEqualTo("a@b.com");
    assertThat(CustomerProfileService.normalisePhone("07700 900123", "mobile"))
        .isEqualTo("07700900123");
    assertThatThrownBy(() -> CustomerProfileService.normaliseEmail("not-an-email"))
        .isInstanceOf(DomainException.class);
    assertThatThrownBy(() -> CustomerProfileService.normalisePhone("123", "mobile"))
        .isInstanceOf(DomainException.class);
  }
}
