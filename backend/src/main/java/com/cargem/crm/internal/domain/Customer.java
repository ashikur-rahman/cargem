package com.cargem.crm.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

/**
 * A person or company the dealership is talking to. The lead points at the customer, never copies
 * it.
 */
@Entity
@Table(name = "customers")
public class Customer {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "public_id", nullable = false, updatable = false)
  private UUID publicId = UUID.randomUUID();

  @Column(name = "first_name", length = 80)
  private String firstName;

  @Column(name = "last_name", length = 80)
  private String lastName;

  @Column(name = "email", columnDefinition = "citext")
  private String email;

  @Column(name = "phone", length = 40)
  private String phone;

  @Column(name = "notes")
  private String notes;

  @Version
  @Column(name = "version", nullable = false)
  private long version;

  @Column(name = "deleted_at")
  private Instant deletedAt;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt = Instant.now();

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt = Instant.now();

  protected Customer() {
    // for JPA
  }

  public Customer(String firstName, String lastName, String email, String phone) {
    this.firstName = trim(firstName);
    this.lastName = trim(lastName);
    this.email = email == null || email.isBlank() ? null : email.trim().toLowerCase();
    this.phone = trim(phone);
  }

  private static String trim(String value) {
    return value == null || value.isBlank() ? null : value.trim();
  }

  /** What the CRM displays and what a template's [customer_name] resolves to. */
  public String displayName() {
    String first = firstName == null ? "" : firstName;
    String last = lastName == null ? "" : lastName;
    String full = (first + " " + last).trim();
    if (!full.isEmpty()) {
      return full;
    }
    return email != null ? email : (phone != null ? phone : "Customer");
  }

  public Long getId() {
    return id;
  }

  public UUID getPublicId() {
    return publicId;
  }

  public String getFirstName() {
    return firstName;
  }

  public String getLastName() {
    return lastName;
  }

  public String getEmail() {
    return email;
  }

  public String getPhone() {
    return phone;
  }

  public String getNotes() {
    return notes;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
