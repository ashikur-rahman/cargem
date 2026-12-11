package com.cargem.crm.internal.repo;

import com.cargem.crm.internal.domain.ApiClient;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApiClientRepository extends JpaRepository<ApiClient, Long> {

  Optional<ApiClient> findByPublicId(UUID publicId);
}
