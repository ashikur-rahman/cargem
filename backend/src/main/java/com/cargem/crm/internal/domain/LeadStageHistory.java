package com.cargem.crm.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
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

  /** ADR-145: how the customer was contacted before this move, joined by commas. */
  @Column(name = "contact_channels", length = 40)
  private String contactChannels;

  /** ADR-145: what the person moving the lead wrote about that contact. */
  @Column(name = "note", length = 1000)
  private String note;

  /** ADR-151: the actor's roles at the time, comma separated; null when the system did it. */
  @Column(name = "actor_role", length = 120)
  private String actorRole;

  /** ADR-151: the lead's site at the time. */
  @Column(name = "site_id")
  private Long siteId;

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

  /** ADR-151: in which role the actor did this, and at which site. */
  public LeadStageHistory in(String role, Long site) {
    this.actorRole = role;
    this.siteId = site;
    return this;
  }

  /** ADR-145: the contact a move into Commu. Started records; an empty list records none. */
  public LeadStageHistory withContact(List<String> channels, String contactNote) {
    this.contactChannels = channels.isEmpty() ? null : String.join(",", channels);
    this.note = contactNote;
    return this;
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

  public String getActorRole() {
    return actorRole;
  }

  public Long getSiteId() {
    return siteId;
  }

  public Long getActorUserId() {
    return actorUserId;
  }

  public String getReason() {
    return reason;
  }

  public List<String> getContactChannels() {
    return contactChannels == null ? List.of() : List.of(contactChannels.split(","));
  }

  public String getNote() {
    return note;
  }

  public Long getDealershipId() {
    return dealershipId;
  }
}
