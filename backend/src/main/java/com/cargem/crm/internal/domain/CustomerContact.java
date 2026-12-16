package com.cargem.crm.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.TenantId;

/** An extra phone or email of a customer (V22_12, ADR-104, FR-CRM-057). */
@Entity
@Table(name = "customer_contacts")
public class CustomerContact {

  public enum Kind {
    PHONE,
    EMAIL
  }

  public enum Label {
    MOBILE,
    HOME,
    WORK,
    OTHER
  }

  /** The dealership this row belongs to. Hibernate writes and filters it (ADR-096). */
  @TenantId
  @Column(name = "dealership_id", nullable = false, updatable = false)
  private Long dealershipId;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "customer_id", nullable = false, updatable = false)
  private Long customerId;

  @Column(nullable = false, length = 8)
  private String kind;

  @Column(nullable = false, length = 254)
  private String value;

  @Column(nullable = false, length = 8)
  private String label;

  @Column(name = "created_by")
  private Long createdBy;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  protected CustomerContact() {
    // for JPA
  }

  public CustomerContact(
      long customerId, Kind kind, String value, Label label, Long createdBy, Instant now) {
    this.customerId = customerId;
    this.kind = kind.name();
    this.value = value;
    this.label = label.name();
    this.createdBy = createdBy;
    this.createdAt = now;
  }

  public Long getId() {
    return id;
  }

  public Long getCustomerId() {
    return customerId;
  }

  public String getKind() {
    return kind;
  }

  public String getValue() {
    return value;
  }

  public String getLabel() {
    return label;
  }
}
