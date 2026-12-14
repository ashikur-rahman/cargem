package com.cargem.crm.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.TenantId;

/**
 * Append-only record of every stage entry. This is what makes days-in-stage and "lost from"
 * answerable without storing a mutable counter (ADR-084).
 */
@Entity
@Table(name = "lead_stage_history")
public class LeadStageHistory {

  /** The dealership this row belongs to. Hibernate writes and filters it (ADR-096). */
  @TenantId
  @Column(name = "dealership_id", nullable = false, updatable = false)
  private Long dealershipId;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "lead_id", nullable = false)
  private Long leadId;

  @Column(name = "from_stage_id")
  private Long fromStageId;

  @Column(name = "to_stage_id", nullable = false)
  private Long toStageId;

  @Column(name = "entered_at", nullable = false)
  private Instant enteredAt;

  @Column(name = "actor_user_id")
  private Long actorUserId;

  @Column(name = "reason", length = 255)
  private String reason;

  protected LeadStageHistory() {
    // for JPA
  }

  public LeadStageHistory(
      Long leadId,
      Long fromStageId,
      Long toStageId,
      Instant enteredAt,
      Long actorUserId,
      String reason) {
    this.leadId = leadId;
    this.fromStageId = fromStageId;
    this.toStageId = toStageId;
    this.enteredAt = enteredAt;
    this.actorUserId = actorUserId;
    this.reason = reason;
  }

  public Long getId() {
    return id;
  }

  public Long getLeadId() {
    return leadId;
  }

  public Long getFromStageId() {
    return fromStageId;
  }

  public Long getToStageId() {
    return toStageId;
  }

  public Instant getEnteredAt() {
    return enteredAt;
  }

  public Long getActorUserId() {
    return actorUserId;
  }

  public String getReason() {
    return reason;
  }

  public Long getDealershipId() {
    return dealershipId;
  }
}
