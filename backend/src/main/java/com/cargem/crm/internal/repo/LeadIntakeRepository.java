package com.cargem.crm.internal.repo;

import com.cargem.crm.internal.domain.LeadIntake;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LeadIntakeRepository extends JpaRepository<LeadIntake, Long> {

  Optional<LeadIntake> findByClientIdAndExternalRef(long clientId, String externalRef);

  Optional<LeadIntake> findByClientIdAndIdempotencyKey(long clientId, String idempotencyKey);
}
