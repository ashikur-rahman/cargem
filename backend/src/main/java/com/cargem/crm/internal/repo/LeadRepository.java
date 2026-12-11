package com.cargem.crm.internal.repo;

import com.cargem.crm.internal.domain.Lead;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LeadRepository extends JpaRepository<Lead, Long> {

  Optional<Lead> findByPublicId(UUID publicId);

  /** The board: open leads only, in stage order, longest-waiting first within a stage. */
  @Query(
      """
      select l from Lead l
        join fetch l.stage s
        join fetch l.customer c
        join fetch l.source src
      where l.wonAt is null and l.lostAt is null
        and l.sandbox = false
        and (:assignedUserId is null or l.assignedUserId = :assignedUserId)
      order by s.position asc, l.enteredStageAt asc
      """)
  List<Lead> findBoard(@Param("assignedUserId") Long assignedUserId, Pageable pageable);

  /** Open leads for one stage, used by the breach scan and the stuck-lead report. */
  @Query(
      """
      select l from Lead l
        join fetch l.stage s
      where l.wonAt is null and l.lostAt is null
        and l.sandbox = false
        and (s.maxDays is not null and l.enteredStageAt < :cutoff)
      order by l.enteredStageAt asc
      """)
  List<Lead> findOlderThan(@Param("cutoff") java.time.Instant cutoff, Pageable pageable);

  @Query(
      "select count(l) from Lead l where l.wonAt is null and l.lostAt is null"
          + " and l.sandbox = false and l.stage.id = :stageId")
  long countOpenByStage(@Param("stageId") long stageId);

  /** Duplicate detection for intake: an open lead for the same customer and VRM (Q-069). */
  @Query(
      """
      select l from Lead l
      where l.customer.id = :customerId
        and l.vehicleVrm = :vrm
        and l.wonAt is null and l.lostAt is null
      order by l.createdAt desc
      """)
  List<Lead> findOpenByCustomerAndVehicle(
      @Param("customerId") long customerId, @Param("vrm") String vrm, Pageable pageable);
}
