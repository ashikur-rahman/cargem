package com.cargem.crm.internal.repo;

import com.cargem.crm.internal.domain.LeadStageHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LeadStageHistoryRepository extends JpaRepository<LeadStageHistory, Long> {

  List<LeadStageHistory> findByLeadIdOrderByEnteredAtDesc(Long leadId);
}
