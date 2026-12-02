package com.cargem.identity.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;

/** Join table for role → permission. */
@Entity
@Table(name = "role_permissions")
@IdClass(RolePermission.Key.class)
public class RolePermission {

  @Id
  @Column(name = "role_id", nullable = false)
  private Long roleId;

  @Id
  @Column(name = "permission_id", nullable = false)
  private Long permissionId;

  protected RolePermission() {
    // for JPA
  }

  public RolePermission(Long roleId, Long permissionId) {
    this.roleId = roleId;
    this.permissionId = permissionId;
  }

  public Long getRoleId() {
    return roleId;
  }

  public Long getPermissionId() {
    return permissionId;
  }

  /** Composite key. */
  public static class Key implements Serializable {
    private Long roleId;
    private Long permissionId;

    public Key() {}

    public Key(Long roleId, Long permissionId) {
      this.roleId = roleId;
      this.permissionId = permissionId;
    }

    @Override
    public boolean equals(Object o) {
      return o instanceof Key k
          && Objects.equals(roleId, k.roleId)
          && Objects.equals(permissionId, k.permissionId);
    }

    @Override
    public int hashCode() {
      return Objects.hash(roleId, permissionId);
    }
  }
}
