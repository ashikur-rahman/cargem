package com.cargem.crm.internal.repo;

import com.cargem.crm.internal.domain.LeadSourceTouch;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LeadSourceTouchRepository extends JpaRepository<LeadSourceTouch, Long> {

  List<LeadSourceTouch> findByLeadIdOrderByTouchedAtAsc(long leadId);

  /** One row per source that has touched the customer, through any of their leads (INT-R-47). */
  interface SourceSummary {
    Long getSourceId();

    long getTouches();

    Instant getFirstTouchedAt();

    Instant getLastTouchedAt();
  }

  @Query(
      """
      select t.sourceId as sourceId, count(t) as touches,
             min(t.touchedAt) as firstTouchedAt, max(t.touchedAt) as lastTouchedAt
      from LeadSourceTouch t
      where t.customerId = :customerId
         or t.leadId in (select l.id from Lead l where l.customer.id = :customerId)
      group by t.sourceId
      order by min(t.touchedAt) asc
      """)
  List<SourceSummary> summariseForCustomer(@Param("customerId") long customerId);
}
