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

  /**
   * The board: open leads and won leads (a won lead stays in the Won column), never lost ones, in
   * stage order, newest first within a stage. Hidden leads only when asked (EP-LBC-008).
   */
  @Query(
      """
      select l from Lead l
        join fetch l.stage s
        left join fetch l.customer c
        join fetch l.source src
      where l.lostAt is null
        and l.sandbox = false
        and (:includeHidden = true or l.boardHiddenAt is null)
        and (:assignedUserId is null or l.assignedUserId = :assignedUserId)
      order by s.position asc, l.createdAt desc, l.id desc
      """)
  List<Lead> findBoard(
      @Param("assignedUserId") Long assignedUserId,
      @Param("includeHidden") boolean includeHidden,
      Pageable pageable);

  /** EP-LBC-025: lost leads, most recently lost first; the same scope as the board. */
  @Query(
      """
      select l from Lead l
        join fetch l.stage s
        left join fetch l.customer c
        join fetch l.source src
      where l.lostAt is not null
        and l.sandbox = false
        and (:assignedUserId is null or l.assignedUserId = :assignedUserId)
      order by l.lostAt desc, l.id desc
      """)
  List<Lead> findLost(@Param("assignedUserId") Long assignedUserId, Pageable pageable);

  @Query(
      """
      select count(l) from Lead l
      where l.lostAt is not null
        and l.sandbox = false
        and (:assignedUserId is null or l.assignedUserId = :assignedUserId)
      """)
  long countLost(@Param("assignedUserId") Long assignedUserId);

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

  /** Whether any lead of this customer, open or closed, was about this registration (ADR-133). */
  boolean existsByCustomerIdAndVehicleVrm(long customerId, String vehicleVrm);

  /** Whether any lead of this customer, open or closed, came in from this source (ADR-133). */
  boolean existsByCustomerIdAndSourceId(long customerId, long sourceId);

  /**
   * Every lead of a customer, newest first: the salesperson's view of all enquiries (LEAD-R-27).
   */
  @Query(
      """
      select l from Lead l
        join fetch l.stage s
        join fetch l.source src
      where l.customer.id = :customerId and l.sandbox = false
      order by l.createdAt desc
      """)
  List<Lead> findByCustomer(@Param("customerId") long customerId);
}
