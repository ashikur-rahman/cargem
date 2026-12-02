package com.cargem.identity.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** A named bundle of permissions. Exactly one role is {@code isSystem} (SYSTEM_ADMIN). */
@Entity
@Table(name = "roles")
public class Role {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "code", nullable = false, length = 64, updatable = false)
  private String code;

  @Column(name = "name", nullable = false, length = 120)
  private String name;

  @Column(name = "description")
  private String description;

  @Column(name = "is_system", nullable = false)
  private boolean system;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt = Instant.now();

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt = Instant.now();

  protected Role() {
    // for JPA
  }

  /**
   * Creates a non-system role. System roles are seeded by migration and are never created at
   * runtime, which is why this factory always sets {@code isSystem = false}.
   */
  public static Role createCustom(String code, String name, String description) {
    Role role = new Role();
    role.code = code;
    role.name = name;
    role.description = description;
    role.system = false;
    return role;
  }

  public Long getId() {
    return id;
  }

  public String getCode() {
    return code;
  }

  public String getName() {
    return name;
  }

  public String getDescription() {
    return description;
  }

  public boolean isSystem() {
    return system;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  @Override
  public boolean equals(Object o) {
    return o instanceof Role r && code != null && code.equals(r.code);
  }

  @Override
  public int hashCode() {
    return code == null ? 0 : code.hashCode();
  }
}
