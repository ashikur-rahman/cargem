package com.cargem.identity.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

/** Join table for user → role. A user must always hold at least one role (enforced in service). */
@Entity
@Table(name = "user_roles")
@IdClass(UserRole.Key.class)
public class UserRole {

  @Id
  @Column(name = "user_id", nullable = false)
  private Long userId;

  @Id
  @Column(name = "role_id", nullable = false)
  private Long roleId;

  @Column(name = "assigned_at", nullable = false)
  private Instant assignedAt = Instant.now();

  @Column(name = "assigned_by")
  private Long assignedBy;

  protected UserRole() {
    // for JPA
  }

  public UserRole(Long userId, Long roleId, Long assignedBy) {
    this.userId = userId;
    this.roleId = roleId;
    this.assignedBy = assignedBy;
  }

  public Long getUserId() {
    return userId;
  }

  public Long getRoleId() {
    return roleId;
  }

  public Instant getAssignedAt() {
    return assignedAt;
  }

  public Long getAssignedBy() {
    return assignedBy;
  }

  /** Composite key. */
  public static class Key implements Serializable {
    private Long userId;
    private Long roleId;

    public Key() {}

    public Key(Long userId, Long roleId) {
      this.userId = userId;
      this.roleId = roleId;
    }

    @Override
    public boolean equals(Object o) {
      return o instanceof Key k
          && Objects.equals(userId, k.userId)
          && Objects.equals(roleId, k.roleId);
    }

    @Override
    public int hashCode() {
      return Objects.hash(userId, roleId);
    }
  }
}
