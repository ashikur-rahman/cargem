package com.cargem.audit.internal.repo;

import com.cargem.audit.api.AuditAction;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** An immutable audit record. Never updated, never deleted (enforced by a trigger). */
@Entity
@Table(name = "audit_logs")
public class AuditLog {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "occurred_at", nullable = false, updatable = false)
  private Instant occurredAt = Instant.now();

  @Column(name = "actor_user_id", updatable = false)
  private Long actorUserId;

  @Column(name = "actor_email_snapshot", length = 255, updatable = false)
  private String actorEmailSnapshot;

  @Column(name = "actor_roles_snapshot", length = 255, updatable = false)
  private String actorRolesSnapshot;

  @Enumerated(EnumType.STRING)
  @Column(name = "action", nullable = false, length = 60, updatable = false)
  private AuditAction action;

  @Column(name = "entity_type", nullable = false, length = 40, updatable = false)
  private String entityType;

  @Column(name = "entity_id", updatable = false)
  private Long entityId;

  @Column(name = "vehicle_id", updatable = false)
  private Long vehicleId;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "changes", columnDefinition = "jsonb", updatable = false)
  private Map<String, Object> changes;

  @Column(name = "reason", length = 500, updatable = false)
  private String reason;

  @Column(name = "outcome", nullable = false, length = 10, updatable = false)
  private String outcome = "SUCCESS";

  @JdbcTypeCode(SqlTypes.INET)
  @Column(name = "ip_address", columnDefinition = "inet", updatable = false)
  private String ipAddress;

  @Column(name = "user_agent", length = 400, updatable = false)
  private String userAgent;

  @Column(name = "request_id", updatable = false)
  private UUID requestId;

  /**
   * The dealership the event happened in (V22). Null for an event that has none: a sign-in attempt
   * for an unknown identity, or a platform event (TQ-10). Written explicitly rather than through
   * {@code @TenantId}, because it is nullable and an event can be recorded before a dealership is
   * in scope.
   */
  @Column(name = "dealership_id", updatable = false)
  private Long dealershipId;

  protected AuditLog() {
    // for JPA
  }

  public AuditLog(
      Instant occurredAt,
      Long actorUserId,
      String actorEmailSnapshot,
      String actorRolesSnapshot,
      AuditAction action,
      String entityType,
      Long entityId,
      Long vehicleId,
      Map<String, Object> changes,
      String reason,
      String outcome,
      String ipAddress,
      String userAgent,
      UUID requestId,
      Long dealershipId) {
    this.occurredAt = occurredAt;
    this.actorUserId = actorUserId;
    this.actorEmailSnapshot = actorEmailSnapshot;
    this.actorRolesSnapshot = actorRolesSnapshot;
    this.action = action;
    this.entityType = entityType;
    this.entityId = entityId;
    this.vehicleId = vehicleId;
    this.changes = changes;
    this.reason = reason;
    this.outcome = outcome;
    this.ipAddress = ipAddress;
    this.userAgent = userAgent;
    this.requestId = requestId;
    this.dealershipId = dealershipId;
  }

  public Long getActorUserId() {
    return actorUserId;
  }

  public Map<String, Object> getChanges() {
    return changes;
  }

  public String getReason() {
    return reason;
  }

  public Long getDealershipId() {
    return dealershipId;
  }

  public Long getId() {
    return id;
  }

  public Instant getOccurredAt() {
    return occurredAt;
  }

  public AuditAction getAction() {
    return action;
  }

  public String getEntityType() {
    return entityType;
  }

  public Long getEntityId() {
    return entityId;
  }

  public String getOutcome() {
    return outcome;
  }
}
