package com.cargem.crm.internal.repo;

import com.cargem.crm.internal.domain.ApiClientKey;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApiClientKeyRepository extends JpaRepository<ApiClientKey, Long> {

  /** Revoked keys are invisible to lookup, so revocation needs no cache invalidation. */
  Optional<ApiClientKey> findByKeyHashAndRevokedAtIsNull(String keyHash);
}
