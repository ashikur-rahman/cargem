package com.cargem.crm.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.crm.api.CrmDtos;
import com.cargem.crm.internal.domain.Lead;
import com.cargem.crm.internal.domain.LeadStageHistory;
import com.cargem.crm.internal.domain.PipelineStage;
import com.cargem.crm.internal.repo.LeadRepository;
import com.cargem.crm.internal.repo.LeadReservationRepository;
import com.cargem.crm.internal.repo.LeadStageHistoryRepository;
import com.cargem.crm.internal.repo.PipelineStageRepository;
import com.cargem.platform.api.Money;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * A reservation a lead email reported (ADR-136, client 2026-12-21): recorded on the lead the email
 * landed on, which then moves forward to Reserved / Deposit. The system never moves a lead
 * backwards, never touches a won or lost lead and reserves no stock vehicle; the lead's own "£99
 * reserved" marker and the "Reserved elsewhere" marker of other leads on that registration are read
 * from here.
 */
@Service
public class LeadReservationService {

  /** The stage a reservation moves a lead to; also the 48-hour review's (LeadReviewService). */
  static final String RESERVED_STAGE = LeadReviewService.QUALIFYING_STAGE;

  /** The stage-history reason of a move made by a reservation email. */
  static final String REASON = "Reservation email";

  private static final String LEAD_BOARD = "LEAD";

  private final LeadReservationRepository reservations;
  private final PipelineStageRepository stages;
  private final LeadStageHistoryRepository history;
  private final LeadRepository leads;
  private final AuditPort audit;

  public LeadReservationService(
      LeadReservationRepository reservations,
      PipelineStageRepository stages,
      LeadStageHistoryRepository history,
      LeadRepository leads,
      AuditPort audit) {
    this.reservations = reservations;
    this.stages = stages;
    this.history = history;
    this.leads = leads;
    this.audit = audit;
  }

  /**
   * Records the reservation once per email and, for an open lead in an earlier stage, moves it to
   * Reserved / Deposit as a system move (no actor). False when this email was already recorded.
   *
   * @param keepIfMovedSince for an email received earlier (the backfill): a lead a person moved
   *     after this moment stays where they put it; null for a new email
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public boolean record(
      Lead lead,
      String vrm,
      BigDecimal amount,
      Instant reservedAt,
      Long ingestionId,
      Instant now,
      Instant keepIfMovedSince) {
    boolean added =
        reservations.add(
            lead.getDealershipId(),
            lead.getId(),
            vrm,
            Money.of(amount).amount(),
            reservedAt,
            ingestionId,
            now);
    if (!added || !lead.isOpen()) {
      return added;
    }
    if (keepIfMovedSince != null
        && history.existsByLeadIdAndActorUserIdIsNotNullAndEnteredAtAfter(
            lead.getId(), keepIfMovedSince)) {
      // Someone worked the lead after this earlier email arrived: their stage stands.
      return true;
    }
    Optional<PipelineStage> target =
        stages.findByBoardAndCode(LEAD_BOARD, RESERVED_STAGE).filter(PipelineStage::isActive);
    PipelineStage from = lead.getStage();
    if (target.isEmpty() || from.getPosition() >= target.get().getPosition()) {
      // Already reserved or further on (Handover): forward only. A dealership that switched the
      // stage off keeps the reservation, and the lead stays where it is.
      return true;
    }
    PipelineStage to = target.get();
    lead.moveTo(to, now);
    leads.save(lead);
    history.save(new LeadStageHistory(lead.getId(), from.getId(), to.getId(), now, null, REASON));
    audit.record(
        AuditAction.STATUS_CHANGED,
        "LEAD",
        lead.getId(),
        null,
        from.getCode() + " -> " + to.getCode() + " (reservation email)",
        Map.of("from", from.getCode(), "to", to.getCode(), "by", "reservation email"));
    return true;
  }

  /** The "£99 reserved" marker of each of these leads that is reserved now. */
  Map<Long, CrmDtos.ReservationItem> markers(long dealershipId, Collection<Long> leadIds) {
    Map<Long, CrmDtos.ReservationItem> out = new HashMap<>();
    reservations
        .reservedOf(dealershipId, leadIds)
        .forEach(
            (leadId, r) ->
                out.put(
                    leadId,
                    new CrmDtos.ReservationItem(r.vrm(), money(r.amount()), r.reservedAt())));
    return out;
  }

  /**
   * The "Reserved elsewhere" marker of each of these open leads: the latest reservation on another
   * open, reserved lead for one of its registrations. Nothing about that lead or its customer.
   */
  Map<Long, CrmDtos.ReservedElsewhere> elsewhereMarkers(
      long dealershipId, Collection<Long> leadIds) {
    Map<Long, CrmDtos.ReservedElsewhere> out = new HashMap<>();
    for (LeadReservationRepository.Elsewhere e : reservations.elsewhereOf(dealershipId, leadIds)) {
      out.putIfAbsent(
          e.forLeadId(),
          new CrmDtos.ReservedElsewhere(e.vrm(), money(e.amount()), e.reservedAt(), null, null));
    }
    return out;
  }

  /** Every reservation on another open, reserved lead for one of this lead's registrations. */
  java.util.List<LeadReservationRepository.Elsewhere> elsewhereOf(long dealershipId, long leadId) {
    return reservations.elsewhereOf(dealershipId, java.util.List.of(leadId));
  }

  static String money(BigDecimal amount) {
    return Money.of(amount).asString();
  }
}
