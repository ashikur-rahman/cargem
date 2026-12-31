package com.cargem.audit.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.audit.internal.repo.AuditLog;
import com.cargem.audit.internal.repo.AuditLogRepository;
import com.cargem.identity.api.IdentityPort;
import com.cargem.identity.internal.security.CargemPrincipal;
import com.cargem.platform.api.tenancy.DealershipScoped;
import com.cargem.platform.internal.web.RequestIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Writes audit rows.
 *
 * <p>Runs in the caller's transaction for state changes, so an audit record exists exactly when the
 * business change it describes exists; a refused attempt has a transaction of its own (ADR-169).
 * Free-text and personal data are never stored: only an allow-list of field names and business
 * values survives redaction.
 */
@Service
public class AuditService implements AuditPort {

  private static final Logger log = LoggerFactory.getLogger(AuditService.class);

  /** Field names whose values are replaced with a marker regardless of caller intent. */
  private static final List<String> REDACTED_FIELDS =
      List.of(
          "password",
          "passwordHash",
          "password_hash",
          "currentPassword",
          "newPassword",
          "token",
          "tokenHash",
          "sessionId",
          "email",
          "phone",
          "address",
          "internalNotes",
          "preparationNotes",
          "drivingLicenceNumber",
          "notes");

  private final AuditLogRepository repository;
  private final Clock clock;
  private final IdentityPort identity;
  private final TransactionTemplate ownTransaction;

  public AuditService(
      AuditLogRepository repository,
      Clock clock,
      IdentityPort identity,
      PlatformTransactionManager transactions) {
    this.repository = repository;
    this.clock = clock;
    this.identity = identity;
    this.ownTransaction = new TransactionTemplate(transactions);
    this.ownTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
  }

  @Override
  @Transactional(readOnly = true)
  public List<Entry> recentFor(AuditAction action, String entityType, long entityId) {
    Long dealership =
        identity.currentUser().map(IdentityPort.CurrentUser::dealershipId).orElse(null);
    if (dealership == null) {
      return List.of();
    }
    return repository
        .findTop50ByDealershipIdAndEntityTypeAndEntityIdAndActionOrderByOccurredAtDesc(
            dealership, entityType, entityId, action)
        .stream()
        .map(a -> new Entry(a.getOccurredAt(), a.getActorUserId(), a.getReason(), a.getChanges()))
        .toList();
  }

  @Override
  @Transactional(propagation = Propagation.REQUIRED)
  public void record(
      AuditAction action,
      String entityType,
      Long entityId,
      Long vehicleId,
      String reason,
      Map<String, Object> changes) {
    try {
      save(action, entityType, entityId, vehicleId, reason, changes, Outcome.SUCCESS);
    } catch (RuntimeException ex) {
      // An audit failure must never break the business operation silently, but it must be loud in
      // logs. In practice this only happens if the database is unavailable.
      log.error(
          "Failed to write audit event action={} entity={}#{}", action, entityType, entityId, ex);
    }
  }

  @Override
  public void recordDenied(
      AuditAction action,
      String entityType,
      Long entityId,
      String reason,
      Map<String, Object> changes) {
    try {
      ownTransaction.executeWithoutResult(
          tx -> save(action, entityType, entityId, null, reason, changes, Outcome.DENIED));
    } catch (RuntimeException ex) {
      // The attempt is refused all the same.
      log.error(
          "Failed to write audit event action={} entity={}#{}", action, entityType, entityId, ex);
    }
  }

  private void save(
      AuditAction action,
      String entityType,
      Long entityId,
      Long vehicleId,
      String reason,
      Map<String, Object> changes,
      Outcome outcome) {
    CargemPrincipal actor = currentPrincipal();
    HttpServletRequest request = currentRequest();
    // The snapshot records which roles the actor held at the time, not their permissions: a
    // role list is short and stable, and it is what an investigator needs. Permission codes
    // would overflow the column and are recoverable from the role at any date.
    String roleSnapshot =
        actor == null ? null : truncate(String.join(",", rolesOf(actor.userId())), 255);
    repository.save(
        new AuditLog(
            clock.instant(),
            actor == null ? null : actor.userId(),
            actor == null ? null : truncate(actor.email(), 255),
            roleSnapshot,
            action,
            entityType,
            entityId,
            vehicleId,
            redact(changes),
            truncate(reason, 500),
            outcome.name(),
            request == null ? null : clientIp(request),
            request == null ? null : truncate(request.getHeader("User-Agent"), 400),
            requestId(request),
            dealershipFor(entityType, entityId)));
  }

  private Map<String, Object> redact(Map<String, Object> changes) {
    if (changes == null || changes.isEmpty()) {
      return null;
    }
    Map<String, Object> safe = new HashMap<>();
    changes.forEach(
        (key, value) -> {
          boolean sensitive = REDACTED_FIELDS.stream().anyMatch(r -> r.equalsIgnoreCase(key));
          safe.put(key, sensitive ? "[redacted]" : value);
        });
    return safe;
  }

  /**
   * Record an event about a specific actor who is not yet (or no longer) in the security context —
   * notably a successful login, which happens before the session exists.
   */
  @Override
  @Transactional(propagation = Propagation.REQUIRED)
  public void recordForActor(
      long actorUserId,
      String actorEmail,
      AuditAction action,
      String entityType,
      Long entityId,
      String reason) {
    // An actor that is not a user (a partner API client passes 0) is named by actorEmail alone: the
    // users foreign key would refuse 0 and take the caller's transaction down with it (D-016).
    Long actorUser = actorUserId > 0 ? actorUserId : null;
    try {
      HttpServletRequest request = currentRequest();
      repository.save(
          new AuditLog(
              clock.instant(),
              actorUser,
              truncate(actorEmail, 255),
              actorUser == null ? null : truncate(String.join(",", rolesOf(actorUser)), 255),
              action,
              entityType,
              entityId,
              null,
              null,
              truncate(reason, 500),
              "SUCCESS",
              request == null ? null : clientIp(request),
              request == null ? null : truncate(request.getHeader("User-Agent"), 400),
              requestId(request),
              scopedDealership()
                  .orElseGet(
                      () ->
                          actorUser == null
                              ? null
                              : identity.dealershipOf(actorUser).orElse(null))));
    } catch (RuntimeException ex) {
      log.error("Failed to write audit event action={} actor={}", action, actorUserId, ex);
    }
  }

  private java.util.List<String> rolesOf(long userId) {
    try {
      return identity.rolesOf(userId).stream().sorted().toList();
    } catch (RuntimeException ex) {
      return java.util.List.of();
    }
  }

  /**
   * The dealership an event belongs to (V22): the acting principal's — a member or a partner client
   * — or, for an event about a user recorded before a session exists (a refused sign-in), that
   * user's own dealership, so their administrators can see it. Otherwise none (TQ-10).
   */
  private Long dealershipFor(String entityType, Long entityId) {
    return scopedDealership()
        .orElseGet(
            () ->
                "USER".equals(entityType) && entityId != null
                    ? identity.dealershipOf(entityId).orElse(null)
                    : null);
  }

  private static java.util.Optional<Long> scopedDealership() {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    return auth != null && auth.getPrincipal() instanceof DealershipScoped scoped
        ? java.util.Optional.of(scoped.dealershipId())
        : java.util.Optional.empty();
  }

  private static String truncate(String value, int max) {
    if (value == null) {
      return null;
    }
    return value.length() <= max ? value : value.substring(0, max);
  }

  private static CargemPrincipal currentPrincipal() {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    return auth != null && auth.getPrincipal() instanceof CargemPrincipal p ? p : null;
  }

  private static HttpServletRequest currentRequest() {
    var attrs = RequestContextHolder.getRequestAttributes();
    return attrs instanceof ServletRequestAttributes sra ? sra.getRequest() : null;
  }

  private static String clientIp(HttpServletRequest request) {
    // Caddy overwrites X-Forwarded-For; Spring's ForwardedHeaderFilter exposes the resolved value.
    String forwarded = request.getHeader("X-Forwarded-For");
    if (forwarded != null && !forwarded.isBlank()) {
      int comma = forwarded.indexOf(',');
      return comma > 0 ? forwarded.substring(0, comma).trim() : forwarded.trim();
    }
    return request.getRemoteAddr();
  }

  private static UUID requestId(HttpServletRequest request) {
    if (request == null) {
      return null;
    }
    Object id = request.getAttribute(RequestIdFilter.ATTRIBUTE);
    if (id == null) {
      return null;
    }
    try {
      return UUID.fromString(id.toString());
    } catch (IllegalArgumentException ex) {
      return null;
    }
  }
}
