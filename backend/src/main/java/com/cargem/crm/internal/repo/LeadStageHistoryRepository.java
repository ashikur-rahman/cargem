package com.cargem.crm.internal.repo;

import com.cargem.crm.internal.domain.LeadStageHistory;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LeadStageHistoryRepository extends JpaRepository<LeadStageHistory, Long> {

  List<LeadStageHistory> findByLeadIdOrderByEnteredAtDesc(Long leadId);

  /** Whether a person (not the system) moved the lead after this moment (ADR-136 backfill). */
  boolean existsByLeadIdAndActorUserIdIsNotNullAndEnteredAtAfter(Long leadId, Instant since);
}
