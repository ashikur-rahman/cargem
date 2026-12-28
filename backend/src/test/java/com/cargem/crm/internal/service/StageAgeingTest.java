package com.cargem.crm.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Stage ageing (ADR-084). The board chip, the stuck-lead report and the breach alert all read this,
 * so an error here silently misreports every lead.
 */
class StageAgeingTest {

  private static final Instant NOW = Instant.parse("2026-12-10T12:00:00Z");

  @Test
  @DisplayName("a stage with no maximum has no clock")
  void noSla() {
    assertThat(StageAgeing.state(NOW.minusSeconds(86_400), null, (short) 2, NOW))
        .isEqualTo(StageAgeing.State.NO_SLA);
    assertThat(StageAgeing.daysRemaining(NOW, null, NOW)).isNull();
  }

  @Test
  @DisplayName("a fresh lead is OK")
  void freshLeadIsOk() {
    assertThat(StageAgeing.state(NOW.minusSeconds(3_600), (short) 7, (short) 2, NOW))
        .isEqualTo(StageAgeing.State.OK);
    assertThat(StageAgeing.daysRemaining(NOW.minusSeconds(3_600), (short) 7, NOW)).isEqualTo(7L);
  }

  @Test
  @DisplayName("at or below the warning threshold the lead is at risk, not breached")
  void atRisk() {
    // 5 days elapsed of 7, 2 remaining, threshold 2 -> at risk
    assertThat(StageAgeing.state(NOW.minusSeconds(5 * 86_400), (short) 7, (short) 2, NOW))
        .isEqualTo(StageAgeing.State.AT_RISK);
    assertThat(StageAgeing.daysRemaining(NOW.minusSeconds(5 * 86_400), (short) 7, NOW))
        .isEqualTo(2L);
  }

  @Test
  @DisplayName("at the maximum the lead is breached")
  void breachedExactlyAtMaximum() {
    assertThat(StageAgeing.state(NOW.minusSeconds(7 * 86_400), (short) 7, (short) 2, NOW))
        .isEqualTo(StageAgeing.State.BREACHED);
    assertThat(StageAgeing.daysRemaining(NOW.minusSeconds(7 * 86_400), (short) 7, NOW)).isZero();
  }

  @Test
  @DisplayName("past the maximum stays breached, never negative")
  void breachedStays() {
    assertThat(StageAgeing.state(NOW.minusSeconds(30 * 86_400), (short) 7, (short) 2, NOW))
        .isEqualTo(StageAgeing.State.BREACHED);
    assertThat(StageAgeing.daysRemaining(NOW.minusSeconds(30 * 86_400), (short) 7, NOW)).isZero();
  }

  @Test
  @DisplayName("days are whole, floored, and never negative if the clock moves backwards")
  void dayArithmetic() {
    assertThat(StageAgeing.daysBetween(NOW.minusSeconds(86_399), NOW)).isZero();
    assertThat(StageAgeing.daysBetween(NOW.minusSeconds(86_400), NOW)).isEqualTo(1L);
    assertThat(StageAgeing.daysBetween(NOW.plusSeconds(3_600), NOW)).isZero();
  }

  @Test
  @DisplayName("a warning threshold of zero means only a breach is flagged")
  void zeroThreshold() {
    assertThat(StageAgeing.state(NOW.minusSeconds(6 * 86_400), (short) 7, (short) 0, NOW))
        .isEqualTo(StageAgeing.State.OK);
    assertThat(StageAgeing.state(NOW.minusSeconds(7 * 86_400), (short) 7, (short) 0, NOW))
        .isEqualTo(StageAgeing.State.BREACHED);
  }

  @Test
  @DisplayName("ADR-143: a 24-hour target counts clock hours, due soon in its last 12")
  void hoursTarget() {
    short t = 24;
    short w = 12;
    assertThat(StageAgeing.stateInHours(NOW.minusSeconds(11 * 3_600), t, w, NOW))
        .isEqualTo(StageAgeing.State.OK);
    assertThat(StageAgeing.stateInHours(NOW.minusSeconds(12 * 3_600), t, w, NOW))
        .isEqualTo(StageAgeing.State.AT_RISK);
    assertThat(StageAgeing.stateInHours(NOW.minusSeconds(24 * 3_600 - 1), t, w, NOW))
        .isEqualTo(StageAgeing.State.AT_RISK);
    assertThat(StageAgeing.stateInHours(NOW.minusSeconds(24 * 3_600), t, w, NOW))
        .isEqualTo(StageAgeing.State.BREACHED);
    assertThat(StageAgeing.stateInHours(NOW, null, w, NOW)).isEqualTo(StageAgeing.State.NO_SLA);
    assertThat(StageAgeing.hoursRemaining(NOW.minusSeconds(5 * 3_600 + 59), t, NOW)).isEqualTo(19L);
    assertThat(StageAgeing.hoursRemaining(NOW.minusSeconds(30 * 3_600), t, NOW)).isEqualTo(0L);
    assertThat(StageAgeing.hoursBetween(NOW.plusSeconds(60), NOW)).isZero();
  }
}
