package com.cargem.identity.internal.repo;

import com.cargem.identity.internal.domain.Role;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RoleRepository extends JpaRepository<Role, Long> {

  Optional<Role> findByCode(String code);

  /**
   * Roles held by a user.
   *
   * <p>Written as native SQL because the join tables are mapped as standalone entities rather than
   * JPA associations: a JPQL {@code join ... on} requires an association path, so silently returns
   * nothing. Native SQL states exactly which columns are joined and cannot mislead.
   */
  @Query(
      value =
          """
          SELECT r.* FROM roles r
            JOIN user_roles ur ON ur.role_id = r.id
          WHERE ur.user_id = :userId
          ORDER BY r.code
          """,
      nativeQuery = true)
  List<Role> findRolesForUser(@Param("userId") Long userId);

  /** The union of permission codes across all roles the user holds. */
  @Query(
      value =
          """
          SELECT DISTINCT p.code FROM permissions p
            JOIN role_permissions rp ON rp.permission_id = p.id
            JOIN user_roles ur       ON ur.role_id = rp.role_id
          WHERE ur.user_id = :userId
          ORDER BY p.code
          """,
      nativeQuery = true)
  List<String> findPermissionCodesForUser(@Param("userId") Long userId);

  /** Permission codes granted by one role. */
  @Query(
      value =
          """
          SELECT DISTINCT p.code FROM permissions p
            JOIN role_permissions rp ON rp.permission_id = p.id
          WHERE rp.role_id = :roleId
          ORDER BY p.code
          """,
      nativeQuery = true)
  List<String> findPermissionCodesForRole(@Param("roleId") Long roleId);

  @Query(
      value =
          """
          SELECT count(DISTINCT ur.user_id) FROM user_roles ur WHERE ur.role_id = :roleId
          """,
      nativeQuery = true)
  long countUsersWithRole(@Param("roleId") Long roleId);
}
