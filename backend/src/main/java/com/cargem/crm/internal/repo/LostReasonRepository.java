package com.cargem.crm.internal.repo;

import com.cargem.crm.internal.domain.LostReason;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LostReasonRepository extends JpaRepository<LostReason, Long> {

  Optional<LostReason> findByCodeAndActiveTrue(String code);

  java.util.List<LostReason> findByActiveTrueOrderByLabelAsc();
}
