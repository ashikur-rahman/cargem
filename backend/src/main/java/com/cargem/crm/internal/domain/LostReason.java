package com.cargem.crm.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.TenantId;

/** A configured reason a lead was lost. Configuration, never free text alone (CFG-R-23…27). */
@Entity
@Table(name = "lost_reasons")
public class LostReason {

  /** The dealership this row belongs to. Hibernate writes and filters it (ADR-096). */
  @TenantId
  @Column(name = "dealership_id", nullable = false, updatable = false)
  private Long dealershipId;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "code", nullable = false, length = 32)
  private String code;

  @Column(name = "label", nullable = false, length = 120)
  private String label;

  @Column(name = "is_active", nullable = false)
  private boolean active = true;

  protected LostReason() {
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

  public boolean isActive() {
    return active;
  }

  public Long getDealershipId() {
    return dealershipId;
  }
}
