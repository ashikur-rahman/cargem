package com.cargem.integration.internal.repo;

import com.cargem.integration.internal.domain.IntegrationConnector;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IntegrationConnectorRepository extends JpaRepository<IntegrationConnector, Long> {

  Optional<IntegrationConnector> findByCode(String code);
}
