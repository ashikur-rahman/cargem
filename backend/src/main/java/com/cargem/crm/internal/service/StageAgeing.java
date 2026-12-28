package com.cargem.crm.internal.service;

import java.time.Duration;
import java.time.Instant;

/**
 * Stage ageing (ADR-084). Pure arithmetic, so the board chip, the stuck-lead report and the breach
 * alert can never disagree about how long a lead has been somewhere.
 */
public final class StageAgeing {

  private StageAgeing() {}

  /** How the board colours a card. */
  public enum State {
    OK,
    AT_RISK,
    BREACHED,
    NO_SLA
  }

  /**
   * @param enteredStageAt when the lead entered its current stage, never null
   * @param maxDays the stage's maximum, null when the stage has no clock
   * @param warningDays days remaining at which the lead is flagged, default 2
   */
  public static State state(Instant enteredStageAt, Short maxDays, short warningDays, Instant now) {
    if (maxDays == null) {
      return State.NO_SLA;
    }
    long elapsed = daysBetween(enteredStageAt, now);
    if (elapsed >= maxDays) {
      return State.BREACHED;
    }
    long remaining = maxDays - elapsed;
    return remaining <= warningDays ? State.AT_RISK : State.OK;
  }

  /** Whole days elapsed, floored, never negative even if the clock moves backwards. */
  public static long daysBetween(Instant from, Instant to) {
    if (from == null || to == null) {
      return 0;
    }
    long seconds = Duration.between(from, to).getSeconds();
    return seconds <= 0 ? 0 : seconds / 86_400L;
  }

  /** Days left before the stage is breached, or null when the stage has no clock. */
  public static Long daysRemaining(Instant enteredStageAt, Short maxDays, Instant now) {
    if (maxDays == null) {
      return null;
    }
    long remaining = maxDays - daysBetween(enteredStageAt, now);
    return Math.max(remaining, 0);
  }

  /** Whole clock hours elapsed, floored, never negative (ADR-143). */
  public static long hoursBetween(Instant from, Instant to) {
    if (from == null || to == null) {
      return 0;
    }
    long seconds = Duration.between(from, to).getSeconds();
    return seconds <= 0 ? 0 : seconds / 3_600L;
  }

  /**
   * ADR-143: the state against a target in clock hours. Breached once the target has passed; due
   * soon when {@code warningHours} or fewer are left.
   */
  public static State stateInHours(
      Instant enteredStageAt, Short targetHours, short warningHours, Instant now) {
    if (targetHours == null) {
      return State.NO_SLA;
    }
    long seconds =
        enteredStageAt == null || now == null
            ? 0
            : Math.max(0, Duration.between(enteredStageAt, now).getSeconds());
    long target = targetHours * 3_600L;
    if (seconds >= target) {
      return State.BREACHED;
    }
    return target - seconds <= warningHours * 3_600L ? State.AT_RISK : State.OK;
  }

  /** Whole hours left before the target passes, or null when the stage has none. */
  public static Long hoursRemaining(Instant enteredStageAt, Short targetHours, Instant now) {
    if (targetHours == null) {
      return null;
    }
    return Math.max(targetHours - hoursBetween(enteredStageAt, now), 0);
  }
}
