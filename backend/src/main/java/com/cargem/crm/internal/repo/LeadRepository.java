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

  List<Lead> findByPublicIdIn(java.util.Collection<UUID> publicIds);

  /**
   * The board: open leads and won leads (a won lead stays in the Won column), never lost ones, in
   * stage order, newest first within a stage, with no limit (ADR-142). Hidden leads only when asked
   * (EP-LBC-008).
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
      @Param("assignedUserId") Long assignedUserId, @Param("includeHidden") boolean includeHidden);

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

  /**
   * ADR-135: a customer's open leads, newest first, of the same kind (live or sandbox) as the
   * enquiry. A known customer's enquiry goes onto one of these instead of opening a new lead.
   */
  @Query(
      """
      select l from Lead l
      where l.customer.id = :customerId
        and l.wonAt is null and l.lostAt is null
        and l.sandbox = :sandbox
      order by l.createdAt desc, l.id desc
      """)
  List<Lead> findOpenByCustomer(
      @Param("customerId") long customerId, @Param("sandbox") boolean sandbox);

  /**
   * EP-LBC-028 (ADR-135): the customer's leads from before this one, newest first, of the same kind
   * (live or sandbox).
   */
  @Query(
      """
      select l from Lead l
        join fetch l.stage s
        join fetch l.source src
      where l.customer.id = :customerId and l.sandbox = :sandbox and l.id <> :leadId
        and (l.createdAt < :createdAt or (l.createdAt = :createdAt and l.id < :leadId))
      order by l.createdAt desc, l.id desc
      """)
  List<Lead> findEarlierOfCustomer(
      @Param("customerId") long customerId,
      @Param("sandbox") boolean sandbox,
      @Param("leadId") long leadId,
      @Param("createdAt") java.time.Instant createdAt,
      Pageable pageable);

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

  @Query("select l from Lead l left join fetch l.customer where l.id in :ids")
  List<Lead> findWithCustomer(@Param("ids") java.util.Collection<Long> ids);
}
