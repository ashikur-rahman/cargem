package com.cargem.identity.internal.repo;

import com.cargem.identity.internal.domain.Role;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Role definitions are global (TQ-2); role assignments are per dealership (V22, design §4.2). Every
 * query about what a user holds therefore names the dealership.
 */
public interface RoleRepository extends JpaRepository<Role, Long> {

  Optional<Role> findByCode(String code);

  /**
   * Roles assigned to a user in one dealership.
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
          WHERE ur.user_id = :userId AND ur.dealership_id = :dealershipId
          ORDER BY r.code
          """,
      nativeQuery = true)
  List<Role> findRolesForUser(
      @Param("userId") Long userId, @Param("dealershipId") Long dealershipId);

  /**
   * The permissions a user holds in one dealership: the union across the roles assigned to them
   * there, and only while that membership is ACTIVE and the dealership active (design §4.2). Roles
   * held in another dealership, or under a suspended or ended membership, grant nothing.
   */
  @Query(
      value =
          """
          SELECT DISTINCT p.code FROM permissions p
            JOIN role_permissions rp      ON rp.permission_id = p.id
            JOIN user_roles ur            ON ur.role_id = rp.role_id
            JOIN dealership_memberships m ON m.user_id = ur.user_id
                                         AND m.dealership_id = ur.dealership_id
            JOIN dealerships d            ON d.id = m.dealership_id
          WHERE ur.user_id = :userId AND ur.dealership_id = :dealershipId
            AND m.status = 'ACTIVE' AND d.active
          ORDER BY p.code
          """,
      nativeQuery = true)
  List<String> findPermissionCodesForUser(
      @Param("userId") Long userId, @Param("dealershipId") Long dealershipId);

  /**
   * Platform permission codes the user holds through an active assignment (MD-08). They are added
   * to the session only when the user is admitted to a dealership, so a platform holder with no
   * live membership still cannot sign in to anything.
   */
  @Query(
      value =
          """
          SELECT permission_code FROM platform_permission_assignments
          WHERE user_id = :userId AND revoked_at IS NULL
          ORDER BY permission_code
          """,
      nativeQuery = true)
  List<String> findActivePlatformPermissionCodes(@Param("userId") Long userId);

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

  /** People holding a role in one dealership; another dealership's staff are not counted. */
  @Query(
      value =
          """
          SELECT count(DISTINCT ur.user_id) FROM user_roles ur
          WHERE ur.role_id = :roleId AND ur.dealership_id = :dealershipId
          """,
      nativeQuery = true)
  long countUsersWithRole(@Param("roleId") Long roleId, @Param("dealershipId") Long dealershipId);
}
