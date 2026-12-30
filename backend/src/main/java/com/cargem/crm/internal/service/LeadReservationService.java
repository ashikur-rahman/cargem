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
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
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
 * from here. A payment a person types in when moving a lead into Reserved / Deposit is kept beside
 * them and shows the same markers (ADR-145).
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
    history.save(
        new LeadStageHistory(lead.getId(), from.getId(), to.getId(), now, null, REASON)
            .in(null, lead.getSiteId()));
    audit.record(
        AuditAction.STATUS_CHANGED,
        "LEAD",
        lead.getId(),
        null,
        from.getCode() + " -> " + to.getCode() + " (reservation email)",
        Map.of("from", from.getCode(), "to", to.getCode(), "by", "reservation email"));
    return true;
  }

  /**
   * ADR-145: a payment the person moving the lead typed in, on the lead's primary registration.
   * Returns the amount as kept.
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public BigDecimal recordTyped(
      Lead lead, BigDecimal amount, String method, long actor, Instant now) {
    BigDecimal kept = Money.of(amount).amount();
    String vrm = lead.getVehicleVrm();
    reservations.addTyped(
        lead.getDealershipId(),
        lead.getId(),
        vrm != null && vrm.matches("[A-Z0-9]{2,10}") ? vrm : null,
        kept,
        method,
        actor,
        now);
    return kept;
  }

  /** The latest payment on this lead, whatever stage it is in (ADR-145). */
  Optional<CrmDtos.ReservationItem> latestOf(Lead lead) {
    return reservations
        .latestOf(lead.getDealershipId(), lead.getId())
        .map(LeadReservationService::item);
  }

  /** Payments with their corrections (ADR-146), read together for one lead or several. */
  record Deposits(
      java.util.List<LeadReservationRepository.Payment> payments,
      java.util.List<LeadReservationRepository.Correction> corrections) {

    /** Who typed each payment and who corrected it, to look their names up in one go. */
    java.util.List<Long> people() {
      return java.util.stream.Stream.concat(
              payments.stream().map(LeadReservationRepository.Payment::recordedBy),
              corrections.stream().map(LeadReservationRepository.Correction::correctedBy))
          .toList();
    }

    /** One lead's payments, latest first, each with its corrections, latest first. */
    java.util.List<CrmDtos.DepositItem> of(long leadId, Map<Long, String> names) {
      return payments.stream()
          .filter(p -> p.leadId() == leadId)
          .map(
              p ->
                  new CrmDtos.DepositItem(
                      p.id(),
                      p.vrm(),
                      money(p.amount()),
                      p.method(),
                      p.reservedAt(),
                      names.get(p.recordedBy()),
                      p.version(),
                      corrections.stream()
                          .filter(c -> c.paymentId() == p.id())
                          .map(
                              c ->
                                  new CrmDtos.DepositCorrection(
                                      c.at(),
                                      names.get(c.correctedBy()),
                                      c.reason(),
                                      money(c.oldAmount()),
                                      c.oldMethod(),
                                      money(c.newAmount()),
                                      c.newMethod()))
                          .toList()))
          .toList();
    }
  }

  /** Every payment on these leads, whatever their stage, with its corrections (ADR-146). */
  Deposits depositsOf(long dealershipId, Collection<Long> leadIds) {
    var payments = reservations.paymentsOf(dealershipId, leadIds);
    // Only a correction raises a payment's version, so most leads need no second look.
    boolean corrected = payments.stream().anyMatch(p -> p.version() > 0);
    return new Deposits(
        payments,
        corrected ? reservations.correctionsOf(dealershipId, leadIds) : java.util.List.of());
  }

  /** One payment on this lead, or nothing when it is not on it. */
  Optional<LeadReservationRepository.Payment> paymentOn(Lead lead, long paymentId) {
    return reservations.paymentsOf(lead.getDealershipId(), java.util.List.of(lead.getId())).stream()
        .filter(p -> p.id() == paymentId)
        .findFirst();
  }

  /**
   * ADR-146: the corrected figures of a typed payment, with the old ones kept. Refused when someone
   * else corrected it since {@code before} was read.
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public void correctTyped(
      Lead lead,
      LeadReservationRepository.Payment before,
      BigDecimal amount,
      String method,
      String reason,
      long actor,
      Instant now) {
    if (!reservations.correct(lead.getDealershipId(), before, amount, method, reason, actor, now)) {
      throw new DomainException(ErrorCode.VERSION_CONFLICT);
    }
  }

  private static CrmDtos.ReservationItem item(LeadReservationRepository.Row r) {
    return new CrmDtos.ReservationItem(
        r.vrm(), money(r.amount()), r.reservedAt(), r.method(), money(r.total()), r.payments());
  }

  /**
   * The "£99" marker, with the total paid (ADR-159), of each of these leads that is reserved now.
   */
  Map<Long, CrmDtos.ReservationItem> markers(long dealershipId, Collection<Long> leadIds) {
    Map<Long, CrmDtos.ReservationItem> out = new HashMap<>();
    reservations.reservedOf(dealershipId, leadIds).forEach((leadId, r) -> out.put(leadId, item(r)));
    return out;
  }

  /**
   * For each of these open leads, every reservation on another open, reserved lead for one of its
   * registrations, newest first. Several leads may reserve the same car (user 21 Dec 15:29).
   */
  java.util.List<LeadReservationRepository.Elsewhere> elsewhereOf(
      long dealershipId, Collection<Long> leadIds) {
    return reservations.elsewhereOf(dealershipId, leadIds);
  }

  /** The other open leads on a registration (see {@link LeadReservationRepository#openOn}). */
  java.util.List<LeadReservationRepository.OpenLead> openOn(
      long dealershipId, long leadId, String vrm, boolean sandbox) {
    return reservations.openOn(dealershipId, leadId, vrm, sandbox);
  }

  /**
   * "Ashi" for Ashikur Rahman: the first four letters of a salesperson's first name, as the client
   * asked for "Reserved by …" (user 21 Dec 15:29); null for nobody.
   */
  static String heldBy(String displayName) {
    if (displayName == null || displayName.isBlank()) {
      return null;
    }
    String first = displayName.strip().split("\\s+")[0];
    int end = first.offsetByCodePoints(0, Math.min(4, first.codePointCount(0, first.length())));
    return first.substring(0, end);
  }

  static String money(BigDecimal amount) {
    return Money.of(amount).asString();
  }
}
