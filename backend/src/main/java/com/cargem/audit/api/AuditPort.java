package com.cargem.audit.api;

import java.util.Map;

/**
 * The audit writer contract.
 *
 * <p>State-changing callers record their event inside the same transaction as the change, so a
 * rolled-back change leaves no audit record and a committed change always has one. A refused
 * attempt is the exception: {@link #recordDenied} keeps it although the refusal undoes everything
 * else. The implementation redacts sensitive fields before persisting.
 */
public interface AuditPort {

  /**
   * Record an event.
   *
   * @param action what happened
   * @param entityType the kind of entity affected ({@code VEHICLE}, {@code USER}, …)
   * @param entityId the affected row, or null for events with no single target
   * @param vehicleId optional denormalised vehicle id, for vehicle-centric investigation
   * @param reason free-text reason, required for some commands
   * @param changes allow-listed before/after values; sensitive fields must be redacted by the
   *     caller
   */
  void record(
      AuditAction action,
      String entityType,
      Long entityId,
      Long vehicleId,
      String reason,
      Map<String, Object> changes);

  /** Convenience for a successful event with no extra detail. */
  default void record(AuditAction action, String entityType, Long entityId) {
    record(action, entityType, entityId, null, null, Map.of());
  }

  /**
   * Record an event attributed to an explicit actor rather than the current security context. Used
   * by authentication, where the principal is not yet established (login) or has just been cleared
   * (logout of an already-invalidated session).
   *
   * <p>An actor that is not a user, such as a partner API client, passes {@code 0} and names itself
   * in {@code actorEmail}; no user id is recorded for it.
   */
  void recordForActor(
      long actorUserId,
      String actorEmail,
      AuditAction action,
      String entityType,
      Long entityId,
      String reason);

  /** One audit row as another module may show it: who, when, and the redacted detail. */
  record Entry(
      java.time.Instant occurredAt, Long actorUserId, String reason, Map<String, Object> changes) {}

  /**
   * The latest 50 events of one kind about one record in the current user's dealership, newest
   * first. Rows hold no personal values (AGENTS §6.5), so they are safe to show as a history.
   */
  java.util.List<Entry> recentFor(AuditAction action, String entityType, long entityId);

  /**
   * Record a refused attempt, with outcome {@link Outcome#DENIED}. The row is saved at once, in a
   * transaction of its own: the caller refuses by throwing, which undoes its own (ADR-169).
   */
  void recordDenied(
      AuditAction action,
      String entityType,
      Long entityId,
      String reason,
      Map<String, Object> changes);

  /** Outcome of the event, persisted so that denied attempts are queryable. */
  enum Outcome {
    SUCCESS,
    DENIED,
    FAILED
  }
}
