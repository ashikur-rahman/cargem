package com.cargem.identity.internal.repo;

import com.cargem.identity.internal.domain.UserRole;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Role assignments, held per dealership since V22. Every read or write of one user's roles names
 * the dealership. Only the role-wide question — who anywhere holds this global role definition — is
 * deliberately unscoped, because a change to the definition affects every holder (TQ-2).
 */
public interface UserRoleRepository extends JpaRepository<UserRole, UserRole.Key> {

  @Query("select ur from UserRole ur where ur.userId = :userId and ur.dealershipId = :dealershipId")
  List<UserRole> findByUserIdInDealership(
      @Param("userId") Long userId, @Param("dealershipId") Long dealershipId);

  /** Every holder of a global role definition, in any dealership. */
  @Query("select ur.userId from UserRole ur where ur.roleId = :roleId")
  List<Long> findUserIdsByRoleId(@Param("roleId") Long roleId);

  @Modifying
  @Query("delete from UserRole ur where ur.userId = :userId and ur.dealershipId = :dealershipId")
  void deleteByUserIdInDealership(
      @Param("userId") Long userId, @Param("dealershipId") Long dealershipId);
}
