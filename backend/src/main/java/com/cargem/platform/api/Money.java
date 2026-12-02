package com.cargem.platform.api;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Objects;

/**
 * Money in Cargem is GBP only, always two decimal places, always {@link BigDecimal}. Values are
 * serialised as decimal strings by the API layer so a JavaScript client never rounds them.
 */
public final class Money {

  public static final int SCALE = 2;
  public static final RoundingMode ROUNDING = RoundingMode.HALF_UP;
  public static final String CURRENCY = "GBP";
  public static final Money ZERO = new Money(BigDecimal.ZERO.setScale(SCALE));

  private final BigDecimal amount;

  private Money(BigDecimal amount) {
    this.amount = amount.setScale(SCALE, ROUNDING);
  }

  public static Money of(BigDecimal value) {
    return value == null ? null : new Money(value);
  }

  public static Money of(String value) {
    return value == null ? null : new Money(new BigDecimal(value));
  }

  public static Money of(long whole) {
    return new Money(BigDecimal.valueOf(whole));
  }

  public BigDecimal amount() {
    return amount;
  }

  /** Decimal string with exactly two places, as used on the wire. */
  public String asString() {
    return amount.toPlainString();
  }

  public Money add(Money other) {
    return new Money(amount.add(other.amount));
  }

  public Money subtract(Money other) {
    return new Money(amount.subtract(other.amount));
  }

  public Money multiply(BigDecimal factor) {
    return new Money(amount.multiply(factor));
  }

  public boolean isZero() {
    return amount.signum() == 0;
  }

  public boolean isNegative() {
    return amount.signum() < 0;
  }

  public boolean isPositive() {
    return amount.signum() > 0;
  }

  public boolean isLessThan(Money other) {
    return amount.compareTo(other.amount) < 0;
  }

  public boolean isGreaterThan(Money other) {
    return amount.compareTo(other.amount) > 0;
  }

  /** Percentage of this amount, e.g. margin percentage. Returns null when the divisor is zero. */
  public BigDecimal percentOf(Money whole) {
    if (whole == null || whole.amount.signum() == 0) {
      return null;
    }
    return amount.multiply(BigDecimal.valueOf(100)).divide(whole.amount, 2, ROUNDING);
  }

  public static BigDecimal percent(BigDecimal numerator, BigDecimal denominator) {
    if (denominator == null || denominator.signum() == 0) {
      return null;
    }
    return numerator.multiply(BigDecimal.valueOf(100)).divide(denominator, 2, ROUNDING);
  }

  @Override
  public boolean equals(Object o) {
    return o instanceof Money m && amount.compareTo(m.amount) == 0;
  }

  @Override
  public int hashCode() {
    return Objects.hash(amount.stripTrailingZeros());
  }

  @Override
  public String toString() {
    return asString();
  }

  /** Application clock; injected so tests are deterministic. */
  public interface TimeSource {
    Instant now();

    ZoneId zone();
  }

  public static TimeSource timeSource(Clock clock) {
    return new TimeSource() {
      @Override
      public Instant now() {
        return clock.instant();
      }

      @Override
      public ZoneId zone() {
        return clock.getZone();
      }
    };
  }
}
