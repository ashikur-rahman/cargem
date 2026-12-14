package com.cargem.identity.internal.repo;

import com.cargem.identity.internal.domain.UserAccount;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Login attempt log. Retained for 90 days; not a long-term audit record. */
public interface LoginAttemptRepository
    extends JpaRepository<com.cargem.identity.internal.domain.LoginAttempt, Long> {

  @Query(
      "select count(a) from LoginAttempt a where lower(a.identifierAttempted) = lower(:identifier) "
          + "and a.successful = false and a.occurredAt > :since")
  long countRecentFailures(@Param("identifier") String identifier, @Param("since") Instant since);

  @Modifying
  @Query("delete from LoginAttempt a where a.occurredAt < :before")
  int deleteOlderThan(@Param("before") Instant before);

  default boolean isLocked(UserAccount user, Instant now) {
    return user.isLocked(now);
  }
}
