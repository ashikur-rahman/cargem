package com.cargem.identity.internal.repo;

import com.cargem.identity.internal.domain.RolePermission;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RolePermissionRepository
    extends JpaRepository<RolePermission, RolePermission.Key> {

  @Query("select rp from RolePermission rp where rp.roleId = :roleId")
  List<RolePermission> findByRoleId(@Param("roleId") Long roleId);

  @Modifying
  @Query("delete from RolePermission rp where rp.roleId = :roleId")
  void deleteByRoleId(@Param("roleId") Long roleId);
}
