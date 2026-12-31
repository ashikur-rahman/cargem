package com.cargem.crm.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.TenantId;

/**
 * One arrival of an enquiry from a source (INT-R-47, MD-14). The same customer may arrive from
 * several sources; the lead keeps its first in {@code leads.source_id}, and this keeps every one.
 * Append-only: the database refuses UPDATE and DELETE (V22_6).
 */
@Entity
@Immutable
@Table(name = "lead_source_touches")
public class LeadSourceTouch {

  /** How the enquiry arrived. {@code MIGRATED} rows were back-filled by V22_6. */
  public enum Channel {
    STAFF,
    API,
    EMAIL,
    MIGRATED,
    WHATSAPP
  }

  /** The dealership this row belongs to. Hibernate writes and filters it (ADR-096). */
  @TenantId
  @Column(name = "dealership_id", nullable = false, updatable = false)
  private Long dealershipId;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "lead_id", nullable = false, updatable = false)
  private Long leadId;

  @Column(name = "customer_id", updatable = false)
  private Long customerId;

  @Column(name = "source_id", nullable = false, updatable = false)
  private Long sourceId;

  @Column(name = "channel", nullable = false, length = 10, updatable = false)
  private String channel;

  @Column(name = "lead_intake_id", updatable = false)
  private Long leadIntakeId;

  /** The email ingestion item this arrival came from (V22_8), if it came from the mailbox. */
  @Column(name = "ingestion_id", updatable = false)
  private Long ingestionId;

  @Column(name = "touched_at", nullable = false, updatable = false)
  private Instant touchedAt;

  @Column(name = "created_by", updatable = false)
  private Long createdBy;

  protected LeadSourceTouch() {
    // for JPA
  }

  public LeadSourceTouch(
      Long leadId,
      Long customerId,
      Long sourceId,
      Channel channel,
      Long leadIntakeId,
      Long ingestionId,
      Instant touchedAt,
      Long createdBy) {
    this.leadId = leadId;
    this.customerId = customerId;
    this.sourceId = sourceId;
    this.channel = channel.name();
    this.leadIntakeId = leadIntakeId;
    this.ingestionId = ingestionId;
    this.touchedAt = touchedAt;
    this.createdBy = createdBy;
  }

  public Long getId() {
    return id;
  }

  public Long getLeadId() {
    return leadId;
  }

  public Long getCustomerId() {
    return customerId;
  }

  public Long getSourceId() {
    return sourceId;
  }

  public String getChannel() {
    return channel;
  }

  public Instant getTouchedAt() {
    return touchedAt;
  }
}
