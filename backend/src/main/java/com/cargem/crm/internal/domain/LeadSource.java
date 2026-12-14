package com.cargem.crm.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.TenantId;

/** Where a lead came from, and how much it is worth (ADR-053: weighted routing by source). */
@Entity
@Table(name = "lead_sources")
public class LeadSource {

  /** The dealership this row belongs to. Hibernate writes and filters it (ADR-096). */
  @TenantId
  @Column(name = "dealership_id", nullable = false, updatable = false)
  private Long dealershipId;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "code", nullable = false, length = 32)
  private String code;

  @Column(name = "label", nullable = false, length = 80)
  private String label;

  /** 1–5. High-conversion sources route first (CRM-R-2). */
  @Column(name = "weight", nullable = false)
  private short weight;

  @Column(name = "is_active", nullable = false)
  private boolean active = true;

  protected LeadSource() {
    // for JPA
  }

  public Long getId() {
    return id;
  }

  public String getCode() {
    return code;
  }

  public String getLabel() {
    return label;
  }

  public short getWeight() {
    return weight;
  }

  public boolean isActive() {
    return active;
  }

  public Long getDealershipId() {
    return dealershipId;
  }
}
