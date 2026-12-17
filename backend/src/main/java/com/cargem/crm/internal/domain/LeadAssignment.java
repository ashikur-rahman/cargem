package com.cargem.crm.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.TenantId;

/** One hand-off of a lead, so "who had this and why" is answerable. Append-only. */
@Entity
@Table(name = "lead_assignments")
public class LeadAssignment {

  /** The dealership this row belongs to. Hibernate writes and filters it (ADR-096). */
  @TenantId
  @Column(name = "dealership_id", nullable = false, updatable = false)
  private Long dealershipId;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "lead_id", nullable = false)
  private Long leadId;

  @Column(name = "from_user_id")
  private Long fromUserId;

  @Column(name = "to_user_id")
  private Long toUserId;

  @Column(name = "assignment_type", nullable = false, length = 16)
  private String assignmentType;

  @Column(name = "reason", length = 255)
  private String reason;

  @Column(name = "actor_user_id")
  private Long actorUserId;

  @Column(name = "assigned_at", nullable = false)
  private Instant assignedAt;

  /** The actor's role codes at the time, comma separated; null for automatic routing (ADR-116). */
  @Column(name = "actor_role", length = 120)
  private String actorRole;

  /** The lead's site at the time of the hand-off (ADR-116). */
  @Column(name = "site_id")
  private Long siteId;

  protected LeadAssignment() {
    // for JPA
  }

  public LeadAssignment(
      Long leadId,
      Long fromUserId,
      Long toUserId,
      String assignmentType,
      String reason,
      Long actorUserId,
      Instant assignedAt) {
    this.leadId = leadId;
    this.fromUserId = fromUserId;
    this.toUserId = toUserId;
    this.assignmentType = assignmentType;
    this.reason = reason;
    this.actorUserId = actorUserId;
    this.assignedAt = assignedAt;
  }

  /** A hand-off with the actor's role and the lead's site recorded (ADR-116). */
  public LeadAssignment(
      Long leadId,
      Long fromUserId,
      Long toUserId,
      String assignmentType,
      String reason,
      Long actorUserId,
      Instant assignedAt,
      String actorRole,
      Long siteId) {
    this(leadId, fromUserId, toUserId, assignmentType, reason, actorUserId, assignedAt);
    this.actorRole = actorRole;
    this.siteId = siteId;
  }

  public String getActorRole() {
    return actorRole;
  }

  public Long getSiteId() {
    return siteId;
  }

  public Long getId() {
    return id;
  }

  public Long getLeadId() {
    return leadId;
  }

  public Long getFromUserId() {
    return fromUserId;
  }

  public Long getToUserId() {
    return toUserId;
  }

  public String getAssignmentType() {
    return assignmentType;
  }

  public String getReason() {
    return reason;
  }

  public Long getActorUserId() {
    return actorUserId;
  }

  public Instant getAssignedAt() {
    return assignedAt;
  }

  public Long getDealershipId() {
    return dealershipId;
  }
}
