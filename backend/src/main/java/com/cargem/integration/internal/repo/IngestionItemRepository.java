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

  /** One page of one state, with the total (EP-MAIL-001, ADR-109). */
  org.springframework.data.domain.Page<IngestionItem> findPageByStateOrderByReceivedAtDescIdDesc(
      String state, Pageable page);

  /** One page of everything but one state (the default list leaves out IGNORED). */
  org.springframework.data.domain.Page<IngestionItem> findPageByStateNotOrderByReceivedAtDescIdDesc(
      String state, Pageable page);

  /** EP-MAIL-001 by tab (ADR-113). */
  org.springframework.data.domain.Page<IngestionItem>
      findPageByStateAndFinanceOrderByReceivedAtDescIdDesc(
          String state, boolean finance, Pageable page);

  org.springframework.data.domain.Page<IngestionItem>
      findPageByStateNotAndFinanceOrderByReceivedAtDescIdDesc(
          String state, boolean finance, Pageable page);

  /** EP-MAIL-001 by tab, from a moment on (the Received today choice). */
  org.springframework.data.domain.Page<IngestionItem>
      findPageByStateAndFinanceAndReceivedAtGreaterThanEqualOrderByReceivedAtDescIdDesc(
          String state, boolean finance, java.time.Instant since, Pageable page);

  org.springframework.data.domain.Page<IngestionItem>
      findPageByStateNotAndFinanceAndReceivedAtGreaterThanEqualOrderByReceivedAtDescIdDesc(
          String state, boolean finance, java.time.Instant since, Pageable page);

  boolean existsByExternalRef(String externalRef);

  java.util.Optional<IngestionItem> findFirstByExternalRefOrderByIdAsc(String externalRef);

  long countByConnectorIdAndReceivedAtAfter(Long connectorId, java.time.Instant after);
}
