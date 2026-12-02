package com.cargem.identity.internal.repo;

import com.cargem.identity.internal.domain.UserToken;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserTokenRepository extends JpaRepository<UserToken, Long> {

  Optional<UserToken> findByTokenHash(String tokenHash);

  @Query(
      "select t from UserToken t where t.userId = :userId and t.purpose = :purpose and t.usedAt is null")
  java.util.List<UserToken> findUnused(
      @Param("userId") Long userId, @Param("purpose") UserToken.Purpose purpose);

  /** Invalidate any earlier token of the same purpose before issuing a new one. */
  @Modifying
  @Query(
      "update UserToken t set t.usedAt = :now where t.userId = :userId and t.purpose = :purpose and t.usedAt is null")
  int invalidateUnused(
      @Param("userId") Long userId,
      @Param("purpose") UserToken.Purpose purpose,
      @Param("now") Instant now);

  @Modifying
  @Query("delete from UserToken t where t.expiresAt < :before")
  int deleteExpiredBefore(@Param("before") Instant before);
}
