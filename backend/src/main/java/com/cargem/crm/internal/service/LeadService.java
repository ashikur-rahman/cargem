package com.cargem.crm.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.crm.api.CrmDtos;
import com.cargem.crm.internal.domain.Customer;
import com.cargem.crm.internal.domain.Lead;
import com.cargem.crm.internal.domain.LeadAssignment;
import com.cargem.crm.internal.domain.LeadSource;
import com.cargem.crm.internal.domain.LeadStageHistory;
import com.cargem.crm.internal.domain.LostReason;
import com.cargem.crm.internal.domain.PipelineStage;
import com.cargem.crm.internal.repo.CustomerRepository;
import com.cargem.crm.internal.repo.LeadAssignmentRepository;
import com.cargem.crm.internal.repo.LeadRepository;
import com.cargem.crm.internal.repo.LeadSourceRepository;
import com.cargem.crm.internal.repo.LeadStageHistoryRepository;
import com.cargem.crm.internal.repo.LostReasonRepository;
import com.cargem.crm.internal.repo.PipelineStageRepository;
import com.cargem.identity.api.IdentityPort;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The lead board and the lead screen.
 *
 * <p>Scope is decided by capability, never by a role name: an actor who may assign leads must be
 * able to see the board, so {@code crm.assign_lead} is the "sees all" signal. Everyone else sees
 * only their own leads. Roles are consulted for nothing.
 */
@Service
public class LeadService {

  private static final String LEAD_BOARD = "LEAD";
  private static final int MAX_BOARD_CARDS = 500;

  private final LeadRepository leads;
  private final CustomerRepository customers;
  private final LeadSourceRepository sources;
  private final PipelineStageRepository stages;
  private final LostReasonRepository lostReasons;
  private final LeadStageHistoryRepository history;
  private final LeadAssignmentRepository assignments;
  private final IdentityPort identity;
  private final AuditPort audit;
  private final Clock clock;

  public LeadService(
      LeadRepository leads,
      CustomerRepository customers,
      LeadSourceRepository sources,
      PipelineStageRepository stages,
      LostReasonRepository lostReasons,
      LeadStageHistoryRepository history,
      LeadAssignmentRepository assignments,
      IdentityPort identity,
      AuditPort audit,
      Clock clock) {
    this.leads = leads;
    this.customers = customers;
    this.sources = sources;
    this.stages = stages;
    this.lostReasons = lostReasons;
    this.history = history;
    this.assignments = assignments;
    this.identity = identity;
    this.audit = audit;
    this.clock = clock;
  }

  // --- Reads ---------------------------------------------------------------

  @Transactional(readOnly = true)
  public CrmDtos.LeadBoard board() {
    Instant now = clock.instant();
    Long scope = canSeeAll() ? null : actorId();
    List<PipelineStage> configured = stages.findByBoardAndActiveTrueOrderByPositionAsc(LEAD_BOARD);
    List<Lead> open = leads.findBoard(scope, PageRequest.of(0, MAX_BOARD_CARDS));

    Map<Long, List<Lead>> byStage =
        open.stream().collect(Collectors.groupingBy(l -> l.getStage().getId()));

    List<CrmDtos.BoardColumn> columns =
        configured.stream()
            .map(
                stage -> {
                  List<Lead> inStage = byStage.getOrDefault(stage.getId(), List.of());
                  return new CrmDtos.BoardColumn(
                      stage.getCode(),
                      stage.getLabel(),
                      stage.getPosition(),
                      stage.getMaxDays(),
                      inStage.size(),
                      inStage.stream().map(lead -> card(lead, now)).toList());
                })
            .toList();

    return new CrmDtos.LeadBoard(columns, open.size(), now);
  }

  @Transactional(readOnly = true)
  public CrmDtos.LeadDetail detail(String publicId) {
    Lead lead = requireLead(publicId);
    requireVisible(lead);
    PipelineStage stage = lead.getStage();
    Instant now = clock.instant();

    List<CrmDtos.StageHistoryItem> stageHistory =
        history.findByLeadIdOrderByEnteredAtDesc(lead.getId()).stream()
            .map(
                h ->
                    new CrmDtos.StageHistoryItem(
                        stageCode(h.getFromStageId()),
                        stageCode(h.getToStageId()),
                        h.getEnteredAt(),
                        h.getActorUserId(),
                        h.getReason()))
            .toList();

    List<CrmDtos.AssignmentItem> assignmentItems =
        assignments.findByLeadIdOrderByAssignedAtDesc(lead.getId()).stream()
            .map(
                a ->
                    new CrmDtos.AssignmentItem(
                        a.getFromUserId(),
                        a.getToUserId(),
                        a.getAssignmentType(),
                        a.getReason(),
                        a.getActorUserId(),
                        a.getAssignedAt()))
            .toList();

    return new CrmDtos.LeadDetail(
        lead.getPublicId().toString(),
        lead.getCustomer().displayName(),
        lead.getCustomer().getEmail(),
        lead.getCustomer().getPhone(),
        lead.getSource().getCode(),
        stage.getCode(),
        stage.getLabel(),
        stage.getMaxDays(),
        StageAgeing.daysBetween(lead.getEnteredStageAt(), now),
        StageAgeing.daysRemaining(lead.getEnteredStageAt(), stage.getMaxDays(), now),
        ageing(lead, now),
        lead.getAssignedUserId(),
        lead.getTemperature(),
        lead.isDoNotContact(),
        lead.getWonAt(),
        lead.getLostAt(),
        lead.getLostReason() == null ? null : lead.getLostReason().getCode(),
        lead.getNotes(),
        lead.getCreatedAt(),
        stageHistory,
        assignmentItems);
  }

  // --- Writes --------------------------------------------------------------

  @Transactional
  public CrmDtos.LeadDetail create(CrmDtos.CreateLeadRequest request) {
    LeadSource source =
        sources
            .findByCodeAndActiveTrue(request.sourceCode() == null ? "OTHER" : request.sourceCode())
            .orElseThrow(
                () -> new DomainException(ErrorCode.VALIDATION_FAILED, "Unknown lead source"));

    PipelineStage first =
        stages
            .findByBoardAndCode(LEAD_BOARD, "NEW_LEAD")
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "NEW_LEAD stage missing"));

    Customer customer =
        customers.save(
            new Customer(
                request.firstName(), request.lastName(), request.email(), request.phone()));

    Instant now = clock.instant();
    long site = identity.siteForNewRecords(dealershipId(), actorId());
    Lead lead = leads.save(new Lead(customer, source, first, site, now));
    lead.assignTo(actorId(), now);

    history.save(
        new LeadStageHistory(lead.getId(), null, first.getId(), now, actorId(), "created"));
    audit.record(AuditAction.LEAD_CREATED, "LEAD", lead.getId(), null, "lead created", null);

    return detail(lead.getPublicId().toString());
  }

  @Transactional
  public CrmDtos.LeadDetail moveStage(String publicId, CrmDtos.MoveStageRequest request) {
    Lead lead = requireLead(publicId);
    requireVisible(lead);
    if (!lead.isOpen()) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "This lead is already closed");
    }

    PipelineStage target =
        stages
            .findByBoardAndCode(LEAD_BOARD, request.stageCode())
            .filter(PipelineStage::isActive)
            .orElseThrow(() -> new DomainException(ErrorCode.VALIDATION_FAILED, "Unknown stage"));

    PipelineStage from = lead.getStage();
    Instant now = clock.instant();
    lead.moveTo(target, now);
    leads.save(lead);

    history.save(
        new LeadStageHistory(lead.getId(), from.getId(), target.getId(), now, actorId(), null));
    audit.record(
        AuditAction.STATUS_CHANGED,
        "LEAD",
        lead.getId(),
        null,
        from.getCode() + " -> " + target.getCode(),
        Map.of("from", from.getCode(), "to", target.getCode()));

    return detail(lead.getPublicId().toString());
  }

  @Transactional
  public CrmDtos.LeadDetail markLost(String publicId, CrmDtos.MarkLostRequest request) {
    Lead lead = requireLead(publicId);
    requireVisible(lead);
    if (request.reasonCode() == null || request.reasonCode().isBlank()) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "A lost reason is required");
    }
    LostReason reason =
        lostReasons
            .findByCodeAndActiveTrue(request.reasonCode())
            .orElseThrow(
                () -> new DomainException(ErrorCode.VALIDATION_FAILED, "Unknown lost reason"));

    Instant now = clock.instant();
    lead.markLost(reason, now, request.note());
    leads.save(lead);
    audit.record(
        AuditAction.STATUS_CHANGED,
        "LEAD",
        lead.getId(),
        null,
        "lost: " + reason.getCode(),
        Map.of("lostFromStage", lead.getStage().getCode(), "reason", reason.getCode()));

    return detail(lead.getPublicId().toString());
  }

  @Transactional
  public CrmDtos.LeadDetail assign(String publicId, CrmDtos.AssignLeadRequest request) {
    Lead lead = requireLead(publicId);
    // A lead is only ever held by someone in its own dealership (V22). Another dealership's user is
    // refused exactly like an unknown one, so the refusal discloses nothing about them.
    if (request.userId() != null && !identity.isMemberOf(request.userId(), dealershipId())) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "Unknown user");
    }
    Instant now = clock.instant();

    Long previous = lead.getAssignedUserId();
    lead.assignTo(request.userId(), now);
    leads.save(lead);
    assignments.save(
        new LeadAssignment(
            lead.getId(),
            previous,
            request.userId(),
            previous == null ? "MANUAL" : "REASSIGN",
            request.reason(),
            actorId(),
            now));
    audit.record(
        AuditAction.ROLE_ASSIGNED,
        "LEAD",
        lead.getId(),
        null,
        "lead assigned",
        Map.of("to", String.valueOf(request.userId())));

    return detail(lead.getPublicId().toString());
  }

  // --- Helpers -------------------------------------------------------------

  private CrmDtos.LeadCard card(Lead lead, Instant now) {
    PipelineStage stage = lead.getStage();
    return new CrmDtos.LeadCard(
        lead.getPublicId().toString(),
        lead.getCustomer().displayName(),
        lead.getCustomer().getPhone(),
        lead.getSource().getCode(),
        stage.getCode(),
        stage.getLabel(),
        stage.getPosition(),
        lead.getAssignedUserId(),
        lead.getTemperature(),
        StageAgeing.daysBetween(lead.getEnteredStageAt(), now),
        StageAgeing.daysRemaining(lead.getEnteredStageAt(), stage.getMaxDays(), now),
        ageing(lead, now));
  }

  private String ageing(Lead lead, Instant now) {
    return StageAgeing.state(
            lead.getEnteredStageAt(),
            lead.getStage().getMaxDays(),
            lead.getStage().getWarningDays(),
            now)
        .name();
  }

  private String stageCode(Long stageId) {
    return stageId == null
        ? null
        : stages.findById(stageId).map(PipelineStage::getCode).orElse(null);
  }

  private Lead requireLead(String publicId) {
    UUID id;
    try {
      id = UUID.fromString(publicId);
    } catch (IllegalArgumentException e) {
      throw new DomainException(ErrorCode.NOT_FOUND, "Lead not found");
    }
    return leads
        .findByPublicId(id)
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Lead not found"));
  }

  /** A salesperson sees only their own leads; anyone who may assign sees the board. */
  private void requireVisible(Lead lead) {
    if (canSeeAll()) {
      return;
    }
    Long actor = actorId();
    if (lead.getAssignedUserId() == null || !lead.getAssignedUserId().equals(actor)) {
      // Deliberately 404, not 403: existence is not disclosed to someone outside the scope.
      throw new DomainException(ErrorCode.NOT_FOUND, "Lead not found");
    }
  }

  private boolean canSeeAll() {
    return identity
        .currentUser()
        .map(u -> u.permissions().contains(com.cargem.identity.api.Permissions.CRM_ASSIGN_LEAD))
        .orElse(false);
  }

  private long dealershipId() {
    return identity
        .currentUser()
        .map(IdentityPort.CurrentUser::dealershipId)
        .orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED));
  }

  private long actorId() {
    return identity
        .currentUser()
        .map(IdentityPort.CurrentUser::id)
        .orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED));
  }
}
