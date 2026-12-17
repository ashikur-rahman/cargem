package com.cargem.crm.internal.repo;

import com.cargem.crm.internal.domain.LeadSource;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LeadSourceRepository extends JpaRepository<LeadSource, Long> {

  Optional<LeadSource> findByCodeAndActiveTrue(String code);

  /** Every active source of the caller's dealership, by label. */
  java.util.List<LeadSource> findByActiveTrueOrderByLabelAsc();
}
