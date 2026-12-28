package com.cargem.crm.internal.service;

import com.cargem.crm.api.CrmDtos;
import com.cargem.crm.internal.domain.Lead;
import com.cargem.crm.internal.domain.LeadAssignment;
import com.cargem.crm.internal.domain.LeadMessage;
import com.cargem.crm.internal.domain.LeadSource;
import com.cargem.crm.internal.domain.LeadStageHistory;
import com.cargem.crm.internal.domain.PipelineStage;
import com.cargem.crm.internal.repo.LeadAssignmentRepository;
import com.cargem.crm.internal.repo.LeadMessageRepository;
import com.cargem.crm.internal.repo.LeadRegistrationRepository;
import com.cargem.crm.internal.repo.LeadRepository;
import com.cargem.crm.internal.repo.LeadSourceRepository;
import com.cargem.crm.internal.repo.LeadSourceTouchRepository;
import com.cargem.crm.internal.repo.LeadStageHistoryRepository;
import com.cargem.crm.internal.repo.PipelineStageRepository;
import com.cargem.identity.api.IdentityPort;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * EP-LBC-028 (ADR-135): a customer's earlier enquiries, read from a later lead. When a customer
 * comes back after a lead was won or lost, the new lead starts afresh, and whoever works it (the
 * Sales Executive it is assigned to, a Sales Manager, an administrator) sees what happened before:
 * the messages, the status changes, the sources and registrations, and who had each lead. Reading
 * them opens nothing else: an earlier lead that belonged to a colleague still cannot be opened or
 * changed by a Sales Executive.
 */
@Service
public class PreviousEnquiryService {

  /** The most earlier enquiries returned, newest first. */
  static final int MAX_EARLIER = 20;

  private final LeadService leadService;
  private final LeadRepository leads;
  private final LeadMessageRepository messages;
  private final LeadStageHistoryRepository history;
  private final LeadAssignmentRepository assignments;
  private final LeadSourceTouchRepository touches;
  private final LeadSourceRepository sources;
  private final LeadRegistrationRepository registrations;
  private final PipelineStageRepository stages;
  private final LeadReservationService reservations;
  private final IdentityPort identity;

  public PreviousEnquiryService(
      LeadService leadService,
      LeadRepository leads,
      LeadMessageRepository messages,
      LeadStageHistoryRepository history,
      LeadAssignmentRepository assignments,
      LeadSourceTouchRepository touches,
      LeadSourceRepository sources,
      LeadRegistrationRepository registrations,
      PipelineStageRepository stages,
      LeadReservationService reservations,
      IdentityPort identity) {
    this.reservations = reservations;
    this.leadService = leadService;
    this.leads = leads;
    this.messages = messages;
    this.history = history;
    this.assignments = assignments;
    this.touches = touches;
    this.sources = sources;
    this.registrations = registrations;
    this.stages = stages;
    this.identity = identity;
  }

  /** The earlier enquiries of this lead's customer; 404 when the caller may not see this lead. */
  @Transactional(readOnly = true)
  public List<CrmDtos.PreviousEnquiry> of(String publicId) {
    Lead current = leadService.requireVisibleLead(publicId);
    if (current.getCustomer() == null) {
      return List.of();
    }
    List<Lead> earlier =
        leads.findEarlierOfCustomer(
            current.getCustomer().getId(),
            current.isSandbox(),
            current.getId(),
            current.getCreatedAt(),
            PageRequest.of(0, MAX_EARLIER));
    if (earlier.isEmpty()) {
      return List.of();
    }
    long dealership = leadService.currentDealershipId();
    Long scope = leadService.visibilityScope();
    Map<Long, String> sites = identity.siteNames(dealership);
    Map<Long, String> stageLabels = new HashMap<>();
    Map<Long, String> sourceCodes = new HashMap<>();

    // Everything each earlier lead needs, then every person named in it in one look-up.
    record Parts(
        Lead lead,
        List<LeadMessage> messages,
        List<LeadStageHistory> changes,
        List<LeadAssignment> hands,
        List<CrmDtos.SourceTouchItem> touches,
        List<String> registrations) {}
    List<Parts> parts = new ArrayList<>();
    Set<Long> people = new LinkedHashSet<>();
    for (Lead lead : earlier) {
      List<LeadMessage> rows = messages.findByLeadIdOrderByOccurredAtAscIdAsc(lead.getId());
      List<LeadStageHistory> changes = history.findByLeadIdOrderByEnteredAtDesc(lead.getId());
      List<LeadAssignment> hands = assignments.findByLeadIdOrderByAssignedAtDesc(lead.getId());
      List<CrmDtos.SourceTouchItem> leadTouches =
          touches.findByLeadIdOrderByTouchedAtAsc(lead.getId()).stream()
              .map(
                  t ->
                      new CrmDtos.SourceTouchItem(
                          sourceCodes.computeIfAbsent(t.getSourceId(), this::sourceCode),
                          t.getChannel(),
                          t.getTouchedAt()))
              .toList();
      List<String> vrms = new ArrayList<>();
      if (lead.getVehicleVrm() != null) {
        vrms.add(lead.getVehicleVrm());
      }
      registrations.list(dealership, lead.getId()).stream()
          .map(LeadRegistrationRepository.Row::vrm)
          .filter(v -> !vrms.contains(v))
          .forEach(vrms::add);
      parts.add(new Parts(lead, rows, changes, hands, leadTouches, vrms));
      people.add(lead.getAssignedUserId());
      rows.forEach(m -> people.add(m.getActorUserId()));
      changes.forEach(h -> people.add(h.getActorUserId()));
      hands.forEach(
          a -> {
            people.add(a.getFromUserId());
            people.add(a.getToUserId());
            people.add(a.getActorUserId());
          });
    }
    LeadReservationService.Deposits paid =
        reservations.depositsOf(dealership, earlier.stream().map(Lead::getId).toList());
    people.addAll(paid.people());
    people.remove(null);
    Map<Long, String> names = new HashMap<>(leadService.displayNames(people));

    List<CrmDtos.PreviousEnquiry> out = new ArrayList<>();
    for (Parts p : parts) {
      Lead lead = p.lead();
      String outcome = lead.getWonAt() != null ? "WON" : lead.getLostAt() != null ? "LOST" : null;
      List<CrmDtos.StatusChange> steps =
          new ArrayList<>(
              p.changes().stream()
                  .map(
                      h ->
                          new CrmDtos.StatusChange(
                              stageLabel(h.getFromStageId(), stageLabels),
                              stageLabel(h.getToStageId(), stageLabels),
                              h.getEnteredAt(),
                              names.get(h.getActorUserId()),
                              h.getReason(),
                              h.getNote()))
                  .toList());
      if (lead.getLostAt() != null) {
        // Lost is an outcome, not a stage (ADR-082), so it has no stage-history row: the step comes
        // from the lead itself, without a name (who marked it lost is in the audit trail).
        steps.add(
            new CrmDtos.StatusChange(
                lead.getStage().getLabel(),
                lead.getLostReason() == null ? "Lost" : "Lost: " + lead.getLostReason().getLabel(),
                lead.getLostAt(),
                null,
                null,
                null));
      }
      out.add(
          new CrmDtos.PreviousEnquiry(
              lead.getPublicId().toString(),
              lead.getCreatedAt(),
              lead.getSource().getCode(),
              lead.getVehicleVrm(),
              p.registrations(),
              p.touches(),
              lead.getStage().getLabel(),
              outcome,
              lead.getWonAt() != null ? lead.getWonAt() : lead.getLostAt(),
              lead.getLostReason() == null ? null : lead.getLostReason().getLabel(),
              lead.getLostAt() == null ? null : lead.getNotes(),
              names.get(lead.getAssignedUserId()),
              scope == null || scope.equals(lead.getAssignedUserId()),
              steps,
              LeadService.assignmentItems(p.hands(), names, sites),
              p.messages().stream().map(m -> LeadConversationService.item(m, names)).toList(),
              paid.of(lead.getId(), names)));
    }
    return out;
  }

  private String stageLabel(Long stageId, Map<Long, String> cache) {
    if (stageId == null) {
      return null;
    }
    return cache.computeIfAbsent(
        stageId, id -> stages.findById(id).map(PipelineStage::getLabel).orElse(null));
  }

  private String sourceCode(Long sourceId) {
    return sourceId == null
        ? null
        : sources.findById(sourceId).map(LeadSource::getCode).orElse(null);
  }
}
