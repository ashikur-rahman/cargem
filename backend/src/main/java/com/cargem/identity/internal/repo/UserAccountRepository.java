package com.cargem.identity.internal.repo;

import com.cargem.identity.internal.domain.UserAccount;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

  /**
   * Resolve a sign-in identifier.
   *
   * <p>Username first, then email. The database forbids a username containing {@code @}, so the two
   * namespaces are disjoint and this precedence can never be ambiguous between two different
   * people. Deleted rows are excluded: an erased account's tombstone username must never resolve.
   */
  default Optional<UserAccount> findByLoginIdentifier(String identifier) {
    Optional<UserAccount> byUsername = findByUsernameIgnoreCase(identifier);
    return byUsername.isPresent() ? byUsername : findByEmail(identifier);
  }

  @Query(
      "select u from UserAccount u where lower(u.username) = lower(:username) and u.deletedAt is null")
  Optional<UserAccount> findByUsernameIgnoreCase(@Param("username") String username);

  @Query("select u from UserAccount u where lower(u.email) = lower(:email) and u.deletedAt is null")
  Optional<UserAccount> findByEmail(@Param("email") String email);

  Optional<UserAccount> findByPublicId(java.util.UUID publicId);

  boolean existsByUsernameIgnoreCase(String username);

  boolean existsByEmailIgnoreCase(String email);

  @Query("select count(u) from UserAccount u where u.deletedAt is null and u.status = 'ACTIVE'")
  long countActive();
}
