package com.cargem.integration.internal.repo;

import com.cargem.integration.internal.domain.IngestionItem;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IngestionItemRepository extends JpaRepository<IngestionItem, Long> {

  Optional<IngestionItem> findByConnectorIdAndExternalRef(long connectorId, String externalRef);

  List<IngestionItem> findAllByOrderByReceivedAtDescIdDesc(Pageable page);

  List<IngestionItem> findByStateOrderByReceivedAtDescIdDesc(String state, Pageable page);

  boolean existsByExternalRef(String externalRef);

  java.util.Optional<IngestionItem> findFirstByExternalRefOrderByIdAsc(String externalRef);

  long countByConnectorIdAndReceivedAtAfter(Long connectorId, java.time.Instant after);
}
