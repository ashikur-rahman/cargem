package com.cargem.identity.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

/**
 * A role held by a user <em>in one dealership</em> (V22, design §4.2). A user must always hold at
 * least one role (enforced in service).
 *
 * <p>The dealership is set explicitly rather than through {@code @TenantId}: this table is read
 * during sign-in and the session check, before any dealership is in scope. The composite foreign
 * key {@code (user_id, dealership_id) → dealership_memberships} refuses an assignment in a
 * dealership the user does not belong to.
 */
@Entity
@Table(name = "user_roles")
@IdClass(UserRole.Key.class)
public class UserRole {

  @Id
  @Column(name = "user_id", nullable = false)
  private Long userId;

  @Id
  @Column(name = "dealership_id", nullable = false)
  private Long dealershipId;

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

  public UserRole(Long userId, Long dealershipId, Long roleId, Long assignedBy) {
    this.userId = userId;
    this.dealershipId = dealershipId;
    this.roleId = roleId;
    this.assignedBy = assignedBy;
  }

  public Long getUserId() {
    return userId;
  }

  public Long getDealershipId() {
    return dealershipId;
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
    private Long dealershipId;
    private Long roleId;

    public Key() {}

    public Key(Long userId, Long dealershipId, Long roleId) {
      this.userId = userId;
      this.dealershipId = dealershipId;
      this.roleId = roleId;
    }

    @Override
    public boolean equals(Object o) {
      return o instanceof Key k
          && Objects.equals(userId, k.userId)
          && Objects.equals(dealershipId, k.dealershipId)
          && Objects.equals(roleId, k.roleId);
    }

    @Override
    public int hashCode() {
      return Objects.hash(userId, dealershipId, roleId);
    }
  }
}
