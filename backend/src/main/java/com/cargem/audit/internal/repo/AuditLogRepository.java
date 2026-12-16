package com.cargem.audit.internal.repo;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

  @Query(
      """
      select a from AuditLog a
      where (:action is null or a.action = :action)
        and (:entityType is null or a.entityType = :entityType)
        and (:entityId is null or a.entityId = :entityId)
        and (:vehicleId is null or a.vehicleId = :vehicleId)
        and (:actorId is null or a.actorUserId = :actorId)
      order by a.occurredAt desc, a.id desc
      """)
  Page<AuditLog> search(
      @Param("action") com.cargem.audit.api.AuditAction action,
      @Param("entityType") String entityType,
      @Param("entityId") Long entityId,
      @Param("vehicleId") Long vehicleId,
      @Param("actorId") Long actorId,
      Pageable pageable);

  List<AuditLog> findTop50ByVehicleIdOrderByOccurredAtDesc(Long vehicleId);

  /** One record's history in its dealership, newest first (served by ix_audit_entity). */
  List<AuditLog> findTop50ByDealershipIdAndEntityTypeAndEntityIdAndActionOrderByOccurredAtDesc(
      Long dealershipId, String entityType, Long entityId, com.cargem.audit.api.AuditAction action);
}
