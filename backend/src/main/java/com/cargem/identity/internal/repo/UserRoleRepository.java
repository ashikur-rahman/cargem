package com.cargem.identity.internal.repo;

import com.cargem.identity.internal.domain.UserRole;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRoleRepository extends JpaRepository<UserRole, UserRole.Key> {

  @Query("select ur from UserRole ur where ur.userId = :userId")
  List<UserRole> findByUserId(@Param("userId") Long userId);

  @Query("select ur.userId from UserRole ur where ur.roleId = :roleId")
  List<Long> findUserIdsByRoleId(@Param("roleId") Long roleId);

  @Modifying
  @Query("delete from UserRole ur where ur.userId = :userId")
  void deleteByUserId(@Param("userId") Long userId);

  @Query("select count(ur) from UserRole ur where ur.userId = :userId")
  long countByUserId(@Param("userId") Long userId);
}
