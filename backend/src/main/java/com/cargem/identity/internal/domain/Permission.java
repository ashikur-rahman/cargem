package com.cargem.identity.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A capability code of the form {@code resource.action}. The catalog is code-managed: it is seeded
 * by migration and never written at runtime, because runtime permission creation is a silent
 * privilege-escalation vector (ADR-014).
 */
@Entity
@Table(name = "permissions")
public class Permission {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "code", nullable = false, length = 80, updatable = false)
  private String code;

  @Column(name = "module", nullable = false, length = 32)
  private String module;

  @Column(name = "description", nullable = false, length = 255)
  private String description;

  @Column(name = "is_dangerous", nullable = false)
  private boolean dangerous;

  protected Permission() {
    // for JPA
  }

  public Long getId() {
    return id;
  }

  public String getCode() {
    return code;
  }

  public String getModule() {
    return module;
  }

  public String getDescription() {
    return description;
  }

  public boolean isDangerous() {
    return dangerous;
  }

  @Override
  public boolean equals(Object o) {
    return o instanceof Permission p && code != null && code.equals(p.code);
  }

  @Override
  public int hashCode() {
    return code == null ? 0 : code.hashCode();
  }
}
