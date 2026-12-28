package com.cargem.crm.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LeadCaptureRulesTest {

  @Test
  @DisplayName("UK numbers in every form the lead emails use become one E.164 number (INT-R-45)")
  void ukNumbersBecomeE164() {
    String n = "+447700900123";
    assertThat(LeadCaptureService.toE164(LeadCaptureService.normalisePhone("07700 900123")))
        .isEqualTo(n);
    assertThat(LeadCaptureService.toE164(LeadCaptureService.normalisePhone("447700900123")))
        .isEqualTo(n);
    assertThat(LeadCaptureService.toE164(LeadCaptureService.normalisePhone("+44 7700 900123")))
        .isEqualTo(n);
    assertThat(LeadCaptureService.toE164(LeadCaptureService.normalisePhone("+44 (0)7700 900123")))
        .isEqualTo(n);
    assertThat(LeadCaptureService.toE164(LeadCaptureService.normalisePhone("0044 7700 900123")))
        .isEqualTo(n);
  }

  @Test
  @DisplayName("a number that is not recognisably UK or international is kept as given")
  void otherNumbersAreKept() {
    assertThat(LeadCaptureService.toE164("+33612345678")).isEqualTo("+33612345678");
    assertThat(LeadCaptureService.toE164("1234567")).isEqualTo("1234567");
  }

  @Test
  @DisplayName("matching looks a UK number up in every form it may be stored in")
  void variantsCoverStoredForms() {
    assertThat(LeadCaptureService.phoneVariants("+447700900123"))
        .containsExactly(
            "+447700900123", "07700900123", "447700900123", "00447700900123", "+4407700900123");
    assertThat(LeadCaptureService.phoneVariants("+33612345678")).containsExactly("+33612345678");
  }
}
