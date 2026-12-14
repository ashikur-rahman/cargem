package com.cargem.crm.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.TenantId;

/**
 * A VRM the customer is interested in. Deliberately separate from {@code customers}: one customer
 * may enquire about several vehicles, and a VRM is not a property of a person.
 */
@Entity
@Table(name = "customer_vehicle_interests")
public class CustomerVehicleInterest {

  /** The dealership this row belongs to. Hibernate writes and filters it (ADR-096). */
  @TenantId
  @Column(name = "dealership_id", nullable = false, updatable = false)
  private Long dealershipId;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "customer_id", nullable = false)
  private Customer customer;

  @Column(nullable = false, length = 10)
  private String vrm;

  @Column(name = "is_primary", nullable = false)
  private boolean primary;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt = Instant.now();

  protected CustomerVehicleInterest() {
    // for JPA
  }

  public CustomerVehicleInterest(Customer customer, String vrm, boolean primary, Instant now) {
    this.customer = customer;
    this.vrm = vrm;
    this.primary = primary;
    this.createdAt = now;
  }

  public Long getId() {
    return id;
  }

  public Customer getCustomer() {
    return customer;
  }

  public String getVrm() {
    return vrm;
  }

  public boolean isPrimary() {
    return primary;
  }

  public Long getDealershipId() {
    return dealershipId;
  }
}
