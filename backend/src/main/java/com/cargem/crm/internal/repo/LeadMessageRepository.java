package com.cargem.crm.internal.repo;

import com.cargem.crm.internal.domain.LeadMessage;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LeadMessageRepository extends JpaRepository<LeadMessage, Long> {

  /** The conversation of one lead, oldest first (CRM-R-105). */
  List<LeadMessage> findByLeadIdOrderByOccurredAtAscIdAsc(Long leadId);
}
