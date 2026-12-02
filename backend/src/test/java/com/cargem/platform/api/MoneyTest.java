package com.cargem.platform.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Money is the single most dangerous type in the system: a floating-point round trip here becomes a
 * wrong margin in a report. These tests pin the arithmetic contract from PRD §7.1.
 */
class MoneyTest {

  @Test
  @DisplayName("always rounds to two decimal places, half up")
  void roundsToTwoPlacesHalfUp() {
    assertThat(Money.of("10.005").asString()).isEqualTo("10.01");
    assertThat(Money.of("10.004").asString()).isEqualTo("10.00");
    assertThat(Money.of(new BigDecimal("15995")).asString()).isEqualTo("15995.00");
  }

  @Test
  @DisplayName("serialises as a string with exactly two decimals, never a float")
  void serialisesAsString() {
    assertThat(Money.of("0").asString()).isEqualTo("0.00");
    assertThat(Money.of("-250.5").asString()).isEqualTo("-250.50");
    assertThat(Money.of("1234567.891").asString()).isEqualTo("1234567.89");
  }

  @Test
  @DisplayName("adds and subtracts without losing a penny")
  void arithmetic() {
    Money purchase = Money.of("12850.00");
    Money prep = Money.of("250.00");
    Money transport = Money.of("370.00");

    Money landed = purchase.add(prep).add(transport);
    assertThat(landed.asString()).isEqualTo("13470.00");

    Money margin = Money.of("15995.00").subtract(landed);
    assertThat(margin.asString()).isEqualTo("2525.00");
  }

  @Test
  @DisplayName("computes a margin percentage to two decimals, and refuses to divide by zero")
  void percentage() {
    assertThat(Money.percent(new BigDecimal("2525.00"), new BigDecimal("15995.00")))
        .isEqualByComparingTo("15.79");
    assertThat(Money.percent(BigDecimal.TEN, BigDecimal.ZERO)).isNull();
  }

  @Test
  @DisplayName("compares by value, not by internal scale")
  void equality() {
    assertThat(Money.of("10.00")).isEqualTo(Money.of("10"));
    assertThat(Money.of("10.00")).isNotEqualTo(Money.of("10.01"));
  }

  @Test
  @DisplayName("guards comparison helpers used by pricing rules")
  void comparisons() {
    Money minimum = Money.of("15000.00");
    assertThat(Money.of("14999.99").isLessThan(minimum)).isTrue();
    assertThat(Money.of("15000.00").isLessThan(minimum)).isFalse();
    assertThat(Money.ZERO.isZero()).isTrue();
    assertThat(Money.of("-1").isNegative()).isTrue();
  }

  @Test
  @DisplayName("rejects text that is not a number rather than silently producing zero")
  void rejectsNonNumeric() {
    assertThatThrownBy(() -> Money.of("not money")).isInstanceOf(NumberFormatException.class);
  }
}
