package com.cargem.crm.internal.service;

import com.cargem.crm.api.CrmDtos;
import com.cargem.crm.internal.domain.Lead;
import com.cargem.crm.internal.domain.PipelineStage;
import com.cargem.crm.internal.repo.LeadReservationRepository;
import com.cargem.identity.api.IdentityPort;
import com.cargem.identity.api.Permissions;
import com.cargem.platform.api.Money;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * What a lead brings into a stage when a person moves it there (ADR-145, user 28 Dec 13:49 and
 * 13:54): into Commu. Started how the customer was contacted, into Reserved / Deposit what was paid
 * and how, into Viewing and Handover when it is booked. A handover may carry a further payment too
 * (ADR-159, user 30 Dec 09:34).
 *
 * <p>Each stage asks by its code, never by its place, so it still asks after the stages are put in
 * another order (ADR-144), and only the stage a lead lands in asks. The details are kept in the
 * move's own transaction: if they are refused, the lead does not move. A payment or a booking the
 * lead already has is not asked for twice, so a lead dragged out and back makes no second payment
 * and no second diary entry. A reservation email moves its lead without coming here ({@link
 * LeadReservationService#record}), because the email already records the money.
 */
@Service
public class StageDetailsService {

  static final String CONTACT_STAGE = "QUALIFIED";
  static final String DEPOSIT_STAGE = LeadReservationService.RESERVED_STAGE;
  static final String VIEWING_STAGE = "BOOKING_VIEWING";
  static final String HANDOVER_STAGE = "HANDOVER";
  static final String WON_STAGE = "WON";

  /** What reserves a car (ADR-081); on its own it is not a deposit (C-1, user 29 Dec 09:49). */
  static final BigDecimal RESERVATION = new BigDecimal("99.00");

  /** The further deposit a lead needs before Won, or more (ADR-081, ADR-148). */
  static final BigDecimal DEPOSIT_FOR_WON = new BigDecimal("401.00");

  /** A viewing is booked as a test drive, titled "Test Drive / Viewing" (user 13:54). */
  static final String VIEWING_TYPE = "TEST_DRIVE";

  static final String HANDOVER_TYPE = "HANDOVER";

  /** The ways to contact a customer, in the order they are written down. */
  private static final Map<String, String> CHANNELS = new LinkedHashMap<>();

  /** The ways a deposit is paid. */
  private static final Map<String, String> METHODS =
      Map.of(
          "CARD_MACHINE", "card machine",
          "BANK_TRANSFER", "bank transfer",
          "STRIPE_LINK", "Stripe link",
          "CASH", "cash");

  static {
    CHANNELS.put("EMAIL", "email");
    CHANNELS.put("SMS", "SMS");
    CHANNELS.put("WHATSAPP", "WhatsApp");
    CHANNELS.put("CALL", "call");
  }

  private static final ZoneId LONDON = ZoneId.of("Europe/London");
  private static final DateTimeFormatter WHEN =
      DateTimeFormatter.ofPattern("EEE d MMM yyyy, HH:mm", Locale.UK).withZone(LONDON);

  private final LeadReservationService reservations;
  private final ActivityService activities;
  private final IdentityPort identity;
  private final Clock clock;

  public StageDetailsService(
      LeadReservationService reservations,
      ActivityService activities,
      IdentityPort identity,
      Clock clock) {
    this.identity = identity;
    this.reservations = reservations;
    this.activities = activities;
    this.clock = clock;
  }

  /**
   * What was kept: {@code reason} in words for the lead's history, the contact and its note for the
   * history row, and {@code audit} with no free text and no contact details (AGENTS §6.5).
   */
  record Kept(String reason, List<String> channels, String note, Map<String, Object> audit) {
    static final Kept NOTHING = new Kept(null, List.of(), null, Map.of());

    static Kept of(String reason, Map<String, Object> audit) {
      return new Kept(reason, List.of(), null, audit);
    }
  }

  /** Checks and keeps what the stage asks for; refused with 422 when something is missing. */
  @Transactional(propagation = Propagation.MANDATORY)
  Kept keep(
      Lead lead, PipelineStage target, CrmDtos.MoveStageRequest request, long actor, Instant now) {
    String stage = target.getCode();
    refuseIfNotAsked(request.contact() != null, CONTACT_STAGE.equals(stage), target);
    refuseIfNotAsked(
        request.deposit() != null,
        DEPOSIT_STAGE.equals(stage) || HANDOVER_STAGE.equals(stage) || WON_STAGE.equals(stage),
        target);
    refuseIfNotAsked(
        request.booking() != null,
        VIEWING_STAGE.equals(stage) || HANDOVER_STAGE.equals(stage),
        target);
    return switch (stage) {
      case CONTACT_STAGE -> contact(request.contact());
      case DEPOSIT_STAGE -> deposit(lead, request.deposit(), actor, now);
      case VIEWING_STAGE -> booking(lead, VIEWING_TYPE, "viewing", request.booking());
      case HANDOVER_STAGE -> handover(lead, request, actor, now);
      case WON_STAGE -> won(lead, request.deposit(), actor, now);
      default -> Kept.NOTHING;
    };
  }

  /** What the lead already has of what the stages ask for, so a pop-up need not ask again. */
  CrmDtos.OnRecord onRecord(Lead lead) {
    return new CrmDtos.OnRecord(
        reservations.latestOf(lead).orElse(null),
        booked(lead, VIEWING_TYPE),
        booked(lead, HANDOVER_TYPE),
        neededForWon(lead).map(n -> Money.of(n).asString()).orElse(null));
  }

  // --- Commu. Started ------------------------------------------------------

  private static Kept contact(CrmDtos.ContactMade contact) {
    List<String> asked =
        contact == null || contact.channels() == null
            ? List.of()
            : contact.channels().stream()
                .map(c -> c == null ? "" : c.trim().toUpperCase(Locale.ROOT))
                .toList();
    if (asked.isEmpty()) {
      throw refuse("Tick how the customer was contacted: email, SMS, WhatsApp or call");
    }
    if (!CHANNELS.keySet().containsAll(asked)) {
      throw refuse("Contact is by email, SMS, WhatsApp or call");
    }
    List<String> channels = CHANNELS.keySet().stream().filter(asked::contains).toList();
    String note = contact.note() == null || contact.note().isBlank() ? null : contact.note().trim();
    Map<String, Object> audit = new LinkedHashMap<>();
    audit.put("contact", channels);
    if (note != null) {
      audit.put("note", Map.of("changed", true));
    }
    return new Kept(
        "Contacted by " + inWords(channels.stream().map(CHANNELS::get).toList()),
        channels,
        note,
        audit);
  }

  // --- Reserved / Deposit --------------------------------------------------

  private Kept deposit(Lead lead, CrmDtos.DepositPaid paid, long actor, Instant now) {
    if (paid == null) {
      return reservations
          .latestOf(lead)
          .map(r -> Kept.of(pounds(new BigDecimal(r.total())) + " already recorded", Map.of()))
          .orElseThrow(() -> refuse("Enter the deposit amount and how it was paid"));
    }
    String method = methodOf(paid.method());
    if ("CASH".equals(method) && !entersCash()) {
      throw new DomainException(
          ErrorCode.FORBIDDEN, "Cash is entered by a Sales Manager. Ask them to record it.");
    }
    BigDecimal amount =
        reservations.recordTyped(lead, paid.amount(), method, paid.paymentsSeen(), actor, now);
    return Kept.of(
        pounds(amount) + " by " + METHODS.get(method), Map.of("deposit", figures(amount, method)));
  }

  /**
   * ADR-148 (MD-16, C-1 and C-2, user 29 Dec 09:49): no lead is Won before its deposit is recorded.
   * The £99 that reserves the car is not enough; what is paid beside it must come to £401 or more.
   * What is still missing can be typed with the move.
   */
  private Kept won(Lead lead, CrmDtos.DepositPaid paid, long actor, Instant now) {
    Kept kept = paid == null ? Kept.NOTHING : deposit(lead, paid, actor, now);
    neededForWon(lead)
        .ifPresent(
            needed -> {
              throw refuse(
                  "Before Won, a lead needs a deposit of "
                      + pounds(DEPOSIT_FOR_WON)
                      + " or more besides the "
                      + pounds(RESERVATION)
                      + " reservation. "
                      + pounds(needed)
                      + " is still to be recorded.");
            });
    return kept;
  }

  /** What must still be paid before Won, or nothing when enough is recorded. */
  private Optional<BigDecimal> neededForWon(Lead lead) {
    List<BigDecimal> paid =
        reservations.depositsOf(lead.getDealershipId(), List.of(lead.getId())).paid();
    BigDecimal needed =
        DEPOSIT_FOR_WON.subtract(paid.stream().reduce(BigDecimal.ZERO, BigDecimal::add));
    // One payment of exactly £99 is the reservation.
    if (paid.stream().anyMatch(a -> a.compareTo(RESERVATION) == 0)) {
      needed = needed.add(RESERVATION);
    }
    return needed.signum() > 0 ? Optional.of(needed) : Optional.empty();
  }

  /**
   * Cash is entered by the Sales Manager (C-2): the holders of crm.configure, as corrections are.
   */
  private boolean entersCash() {
    return identity
        .currentUser()
        .map(u -> u.permissions().contains(Permissions.CRM_CONFIGURE))
        .orElse(false);
  }

  /**
   * EP-LBC-033 (ADR-146, user 28 Dec 16:06): puts right a deposit that was typed wrongly, on an
   * open, won or lost lead, because what was paid does not depend on where the lead stands. The
   * move that recorded it keeps its own words; the old and the new figures are kept with who, when
   * and why. A payment an email reported stays as the email has it. Returns what the audit records,
   * without the reason's words (AGENTS §6.5).
   */
  @Transactional(propagation = Propagation.MANDATORY)
  Map<String, Object> correctDeposit(
      Lead lead, long depositId, CrmDtos.CorrectDepositRequest request, long actor, Instant now) {
    LeadReservationRepository.Payment before = depositOn(lead, depositId, request.version());
    if (before.method() == null) {
      throw refuse("A payment reported by a reservation email cannot be corrected");
    }
    String reason = request.reason() == null ? "" : request.reason().trim();
    if (reason.isEmpty()) {
      throw refuse("Give a reason for correcting this deposit");
    }
    String method = methodOf(request.method());
    BigDecimal amount = Money.of(request.amount()).amount();
    if (amount.compareTo(before.amount()) == 0 && method.equals(before.method())) {
      throw refuse("Change the amount or how it was paid");
    }
    reservations.correctTyped(lead, before, amount, method, reason, actor, now);
    return Map.of(
        "depositId",
        before.id(),
        "from",
        figures(before.amount(), before.method()),
        "to",
        figures(amount, method),
        "reasonGiven",
        true);
  }

  /**
   * EP-LBC-037 (ADR-162, user 31 Dec 10:26): takes a deposit off an open, won or lost lead, typed
   * in or reported by an email, when it was recorded by mistake or paid back. The lead stays in its
   * stage. Returns what the audit records, without the reason's words (AGENTS §6.5).
   */
  @Transactional(propagation = Propagation.MANDATORY)
  Map<String, Object> removeDeposit(
      Lead lead, long depositId, CrmDtos.RemoveDepositRequest request, long actor, Instant now) {
    LeadReservationRepository.Payment deposit = depositOn(lead, depositId, request.version());
    String reason = request.reason() == null ? "" : request.reason().trim();
    if (reason.isEmpty()) {
      throw refuse("Give a reason for removing this deposit");
    }
    reservations.remove(lead, deposit, reason, actor, now);
    return Map.of(
        "depositId",
        deposit.id(),
        "removed",
        figures(
            deposit.amount(), deposit.method() == null ? "RESERVATION_EMAIL" : deposit.method()),
        "reasonGiven",
        true);
  }

  /** The deposit a manager is changing, as they saw it; one removed already is not there. */
  private LeadReservationRepository.Payment depositOn(Lead lead, long depositId, long seen) {
    LeadReservationRepository.Payment deposit =
        reservations
            .paymentOn(lead, depositId)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Deposit not found"));
    if (deposit.version() != seen) {
      throw new DomainException(ErrorCode.VERSION_CONFLICT);
    }
    if (deposit.removal() != null) {
      throw refuse("This deposit was removed from the lead");
    }
    return deposit;
  }

  private static String methodOf(String typed) {
    String method = typed == null ? "" : typed.trim().toUpperCase(Locale.ROOT);
    if (!METHODS.containsKey(method)) {
      throw refuse("A deposit is paid by card machine, bank transfer, Stripe link or cash");
    }
    return method;
  }

  private static Map<String, Object> figures(BigDecimal amount, String method) {
    return Map.of("amount", Money.of(amount).asString(), "method", method);
  }

  // --- Viewing and Handover ------------------------------------------------

  private Kept booking(Lead lead, String type, String what, CrmDtos.StageBooking wanted) {
    if (wanted == null || wanted.dueAt() == null) {
      CrmDtos.BookedItem booked = booked(lead, type);
      if (booked == null) {
        throw refuse("Choose the day and time of the " + what);
      }
      return Kept.of("Already booked for " + WHEN.format(booked.dueAt()), Map.of());
    }
    CrmDtos.ActivityItem made =
        activities.bookForStage(lead.getId(), type, wanted.dueAt(), wanted.endsAt());
    return Kept.of(
        "Booked for " + WHEN.format(made.dueAt()),
        Map.of("activityId", made.id(), "activityType", type));
  }

  /**
   * ADR-159 (user 30 Dec 09:34): the handover is booked as before, and what the customer pays at
   * that point, if anything, is recorded with it by the same rules as any deposit.
   */
  private Kept handover(Lead lead, CrmDtos.MoveStageRequest request, long actor, Instant now) {
    Kept booked = booking(lead, HANDOVER_TYPE, "handover", request.booking());
    if (request.deposit() == null) {
      return booked;
    }
    Kept paid = deposit(lead, request.deposit(), actor, now);
    Map<String, Object> audit = new LinkedHashMap<>(booked.audit());
    audit.putAll(paid.audit());
    return Kept.of(booked.reason() + "; " + paid.reason(), audit);
  }

  /** The lead's booking of this type from today on, in London, that was not cancelled. */
  private CrmDtos.BookedItem booked(Lead lead, String type) {
    Instant today = LocalDate.now(clock.withZone(LONDON)).atStartOfDay(LONDON).toInstant();
    return activities.bookedFrom(lead.getDealershipId(), lead.getId(), type, today).orElse(null);
  }

  // --- helpers -------------------------------------------------------------

  private static void refuseIfNotAsked(boolean given, boolean asked, PipelineStage target) {
    if (given && !asked) {
      // Never dropped in silence: a payment sent with the wrong stage would otherwise be lost.
      throw refuse("Those details do not belong to " + target.getLabel());
    }
  }

  private static DomainException refuse(String message) {
    return new DomainException(ErrorCode.VALIDATION_FAILED, message);
  }

  /** "email", "email and call", "email, SMS and call". */
  private static String inWords(List<String> words) {
    List<String> first = new ArrayList<>(words);
    String last = first.remove(first.size() - 1);
    return first.isEmpty() ? last : String.join(", ", first) + " and " + last;
  }

  /** "£99", "£1,250", "£99.50": as the screens write money (format.ts). */
  private static String pounds(BigDecimal amount) {
    String text =
        new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.UK)).format(amount);
    return "£" + (text.endsWith(".00") ? text.substring(0, text.length() - 3) : text);
  }
}
