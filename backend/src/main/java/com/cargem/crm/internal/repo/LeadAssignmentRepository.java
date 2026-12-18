package com.cargem.crm.internal.repo;

import com.cargem.crm.internal.domain.LeadAssignment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LeadAssignmentRepository extends JpaRepository<LeadAssignment, Long> {

  List<LeadAssignment> findByLeadIdOrderByAssignedAtDesc(Long leadId);

  List<LeadAssignment> findByLeadIdInOrderByAssignedAtDesc(java.util.Collection<Long> leadIds);

  /** EP-LBC-024: the newest hand-offs to one person after a moment. */
  List<LeadAssignment> findTop20ByToUserIdAndAssignedAtAfterOrderByAssignedAtDesc(
      Long toUserId, java.time.Instant after);
}
