package com.cargem.crm.api;

import java.time.Instant;
import java.util.List;

/** Request and response shapes for the CRM lead board and lead screen. */
public final class CrmDtos {

  /**
   * One card on the board. Days and state are computed server-side so card and report cannot
   * disagree.
   */
  public record LeadCard(
      String publicId,
      String customerName,
      String customerPhone,
      String sourceCode,
      String stageCode,
      String stageLabel,
      short stagePosition,
      Long assignedUserId,
      String temperature,
      long daysInStage,
      Long daysRemaining,
      String ageing,
      String assignedUserName,
      boolean open,
      boolean hidden,
      Instant createdAt,
      String vehicleRegistration,
      String siteName,
      Instant nextFollowUpAt,
      // The customer profile, so the dashboard counts people rather than enquiries (client
      // 2026-12-18).
      String customerPublicId,
      // ADR-136: the lead's own reservation while it is reserved, and the reservations on other
      // leads for one of its registrations, one per lead, newest first (several may reserve the
      // same car: user 21 Dec 15:29); absent when there is none.
      ReservationItem reservation,
      List<ReservedElsewhere> reservedElsewhere,
      // ADR-143: whole clock hours in the stage, and hours left before its target (absent when the
      // stage has none).
      long hoursInStage,
      Long hoursRemaining,
      // ADR-149: why the lead is hot, warm or cold; absent on a closed lead, as temperature is.
      TemperatureInfo temperatureInfo) {}

  /**
   * ADR-149: why a lead has its temperature. {@code marked} when a person set it by hand: then when
   * they did, until when it holds, and the reason they gave, if any. Otherwise the system worked it
   * out and {@code why} says from what.
   */
  public record TemperatureInfo(
      String why, boolean marked, Instant markedAt, Instant until, String reason) {}

  /**
   * EP-LBC-034 (ADR-149): HOT, WARM or COLD, or no temperature to go back to automatic. A hot lead
   * marked cold needs a reason.
   */
  public record MarkTemperatureRequest(
      String temperature, @jakarta.validation.constraints.Size(max = 500) String reason) {}

  /**
   * EP-LBC-035/036 (ADR-150): an open lead nothing was recorded on since {@code quietSince}; {@code
   * nudges} is how many times its owner has been nudged.
   */
  public record QuietLead(
      String publicId,
      String name,
      String vehicleRegistration,
      String stageLabel,
      String assignedUserName,
      Instant quietSince,
      long hoursQuiet,
      long nudges) {}

  /**
   * ADR-136: a paid reservation a lead email reported: the registration it named (absent when it
   * named none), the amount as a money string, and when the customer made it.
   */
  public record ReservationItem(
      String registration,
      String amount,
      Instant reservedAt,
      // ADR-145: CARD_MACHINE, BANK_TRANSFER, STRIPE_LINK or CASH; absent when an email reported
      // it.
      String method,
      // ADR-159: everything paid on the lead so far, and in how many payments; the fields above are
      // the latest one's.
      String total,
      int payments) {}

  /**
   * ADR-136: another open, reserved lead holds a reservation for one of this lead's registrations.
   * Its customer is never named. {@code heldBy} is the first four letters of its salesperson's
   * name, for "Reserved by Ashi" (user 21 Dec 15:29; absent when nobody holds it). On the lead page
   * {@code assignedUserName} says who holds it, and {@code leadPublicId} is there only for a caller
   * who may open it; a board card carries neither.
   */
  public record ReservedElsewhere(
      String registration,
      String amount,
      Instant reservedAt,
      String leadPublicId,
      String assignedUserName,
      String heldBy) {}

  /**
   * ADR-136 (user 21 Dec 15:29): on a reserved lead, another open lead on the reserved car. Its
   * customer is never named: {@code heldBy} is the first four letters of its salesperson's name
   * (absent when unassigned), {@code reserved} whether it holds a reservation too, and {@code
   * leadPublicId} is there only for a caller who may open it.
   */
  public record OpenOnRegistration(
      String registration, String heldBy, boolean reserved, String leadPublicId) {}

  /** A column: its configuration plus the cards in it. */
  public record BoardColumn(
      String code,
      String label,
      short position,
      Short maxDays,
      long count,
      List<LeadCard> leads,
      // ADR-143: the stage's target in clock hours; absent when it has none.
      Short targetHours) {}

  /**
   * ADR-143: one lead board stage's settings. {@code targetHours} is absent when the stage has no
   * target (a final stage never has one).
   */
  public record StageSetting(
      String code,
      String label,
      short position,
      Short targetHours,
      short warningHours,
      boolean terminal,
      int version) {}

  /** ADR-143: a change to one stage; {@code warningHours} absent keeps the current value. */
  public record StageSettingChange(
      String code, String label, Short targetHours, Short warningHours, Integer version) {}

  /**
   * EP-LBC-032 request. {@code order}, when present, is every working stage's code in its new order
   * (user 28 Dec 13:13); a final stage always stays last.
   */
  public record StageSettingsUpdate(List<StageSettingChange> stages, List<String> order) {}

  public record LeadBoard(List<BoardColumn> columns, long totalOpen, Instant asOf) {}

  /**
   * EP-LBC-025: lost leads for the list view (client 21 Dec). {@code total} counts them all; {@code
   * leads} holds the most recently lost, at most 500, as board cards with the stage they were in.
   */
  public record LostLeads(long total, List<LeadCard> leads) {}

  /** EP-LBC-008. */
  public record BoardVisibilityRequest(boolean hidden) {}

  /** EP-LBC-030: how many of the leads asked for changed. */
  public record BoardVisibilityResult(int changed) {}

  /** One entry of a lead's conversation (EP-LBC-009). */
  public record MessageItem(
      long id,
      String channel,
      String direction,
      String subject,
      String body,
      String sendStatus,
      String failureReason,
      Instant occurredAt,
      String actorName) {}

  /**
   * EP-LBC-023: one inbox row per lead, its latest message. SMS and WhatsApp rows are recorded
   * messages, never delivered ones (no provider, OD-INT-7).
   */
  public record InboxItem(
      String leadPublicId,
      String leadName,
      String vehicleRegistration,
      String assignedUserName,
      String channel,
      String direction,
      String subject,
      String snippet,
      String sendStatus,
      Instant occurredAt,
      String actorName,
      long messageCount,
      long unread) {}

  /**
   * EP-LBC-024: a lead someone else handed to the caller, for the in-app "assigned to you" notice
   * (client 18 Dec). Only leads the caller still holds and that are still open.
   */
  public record AssignedToMe(
      long assignmentId,
      String leadPublicId,
      String leadName,
      String vehicleRegistration,
      String assignmentType,
      Instant assignedAt,
      String actorName) {}

  /** EP-LBC-010: a comment, an email, or a recorded SMS or WhatsApp message. */
  public record NewMessageRequest(
      @jakarta.validation.constraints.NotBlank String channel,
      @jakarta.validation.constraints.Size(max = 200) String subject,
      @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 20000)
          String body) {}

  public record StageHistoryItem(
      String fromStageCode,
      String toStageCode,
      Instant enteredAt,
      Long actorUserId,
      String reason,
      // ADR-145: how the customer was contacted (EMAIL, SMS, WHATSAPP, CALL) and the note, on a
      // move
      // into Commu. Started; absent on every other.
      List<String> contactChannels,
      String note,
      // ADR-151: who, in which role, at which site. No name with an actor id: a former user. No
      // actor id: the system did it, and reason says from what.
      String actorName,
      String actorRole,
      String siteName) {}

  public record AssignmentItem(
      Long fromUserId,
      Long toUserId,
      String assignmentType,
      String reason,
      Long actorUserId,
      Instant assignedAt,
      String fromUserName,
      String toUserName,
      // ADR-116: who did it, in which role, at which site. Null where not recorded (before V22_22).
      String actorName,
      String actorRole,
      String siteName) {}

  /** EP-LBC-021: a lead held 48 hours without a reservation or deposit (ADR-118, MD-07). */
  public record ReviewDueItem(
      String publicId,
      String name,
      String vehicleRegistration,
      String sourceCode,
      String stageLabel,
      long assignedUserId,
      String assignedUserName,
      String siteName,
      Instant heldSince,
      long hoursHeld) {}

  /** EP-LBC-022: a manager's review of a due lead; the note is optional. */
  public record ReviewLeadRequest(@jakarta.validation.constraints.Size(max = 500) String note) {}

  /** EP-CUST-007: one hand-off on any of a customer's leads (ADR-116). */
  public record CustomerAssignmentItem(
      String leadPublicId, String vehicleRegistration, AssignmentItem assignment) {}

  /** One arrival from a source on this lead (INT-R-47). */
  public record SourceTouchItem(String sourceCode, String channel, Instant touchedAt) {}

  /** One enquiry of the same customer: every vehicle they asked about (LEAD-R-27). */
  public record EnquiryItem(
      String publicId,
      String vehicleRegistration,
      String sourceCode,
      String stageCode,
      boolean open,
      Instant createdAt,
      // ADR-128: who works the lead now, and how it ended. Null when unassigned or still open.
      String assignedUserName,
      String outcome,
      // ADR-135: whether the caller may open this lead (a Sales Executive only their own).
      boolean openable) {}

  /**
   * The lead screen: customer, vehicle interest, communication and activity are separate endpoints.
   *
   * <p>{@code customerPublicId} is null when the enquiry had no phone or email ({@code
   * customerMatch} NONE) or matched more than one customer (AMBIGUOUS). {@code outcome} is set only
   * in the response to {@code POST /leads}: CREATED, ATTACHED, or ATTACHED_ELSEWHERE when the
   * enquiry went onto a colleague's open lead the caller may not open (ADR-135); that reply carries
   * only {@code publicId}, {@code assignedUserName} and {@code outcome}.
   */
  public record LeadDetail(
      String publicId,
      String customerName,
      String customerEmail,
      String customerPhone,
      String sourceCode,
      String stageCode,
      String stageLabel,
      Short stageMaxDays,
      Long daysInStage,
      Long daysRemaining,
      String ageing,
      Long assignedUserId,
      String temperature,
      boolean doNotContact,
      Instant wonAt,
      Instant lostAt,
      String lostReasonCode,
      String notes,
      Instant createdAt,
      List<StageHistoryItem> stageHistory,
      List<AssignmentItem> assignments,
      String customerPublicId,
      String customerMatch,
      String intakeFirstName,
      String intakeLastName,
      String vehicleRegistration,
      boolean stockVehicleLinked,
      List<SourceTouchItem> sourceTouches,
      List<EnquiryItem> customerEnquiries,
      String assignedUserName,
      boolean boardHidden,
      String outcome,
      // ADR-134: the registration as received and every registration; vehicleRegistration is the
      // primary. The source it came in on (sourceCode) is its primary source (ADR-135).
      String receivedRegistration,
      List<RegistrationItem> registrations,
      // ADR-136: the lead's reservation while it is reserved; reservations on other leads for one
      // of its registrations (open leads only).
      ReservationItem reservation,
      List<ReservedElsewhere> reservedElsewhere,
      // ADR-136 (user 21 Dec 15:29): on a reserved lead, the other open leads on the reserved car.
      List<OpenOnRegistration> openElsewhere,
      // ADR-145: what this open lead already has of what the stages ask for.
      OnRecord onRecord,
      // ADR-146: every payment on the lead, whatever its stage, latest first.
      List<DepositItem> deposits,
      // ADR-149: why the lead is hot, warm or cold; absent on a closed lead.
      TemperatureInfo temperatureInfo) {

    /** ADR-135: the reply when a capture went onto an open lead the caller may not open. */
    public static LeadDetail attachedElsewhere(String publicId, String assignedUserName) {
      return new LeadDetail(
          publicId,
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          false,
          null,
          null,
          null,
          null,
          null,
          List.of(),
          List.of(),
          null,
          null,
          null,
          null,
          null,
          false,
          List.of(),
          List.of(),
          assignedUserName,
          false,
          "ATTACHED_ELSEWHERE",
          null,
          List.of(),
          null,
          List.of(),
          List.of(),
          null,
          List.of(),
          null);
    }

    public LeadDetail withOutcome(String value) {
      return new LeadDetail(
          publicId,
          customerName,
          customerEmail,
          customerPhone,
          sourceCode,
          stageCode,
          stageLabel,
          stageMaxDays,
          daysInStage,
          daysRemaining,
          ageing,
          assignedUserId,
          temperature,
          doNotContact,
          wonAt,
          lostAt,
          lostReasonCode,
          notes,
          createdAt,
          stageHistory,
          assignments,
          customerPublicId,
          customerMatch,
          intakeFirstName,
          intakeLastName,
          vehicleRegistration,
          stockVehicleLinked,
          sourceTouches,
          customerEnquiries,
          assignedUserName,
          boardHidden,
          value,
          receivedRegistration,
          registrations,
          reservation,
          reservedElsewhere,
          openElsewhere,
          onRecord,
          deposits,
          temperatureInfo);
    }
  }

  /**
   * ADR-146: a payment on a lead as it stands now. {@code method} is absent when a reservation
   * email reported it, and only one with a method, typed in by hand, can be corrected. {@code
   * emailReports} are the reservations that emails reported for this same payment besides, which
   * add nothing to it. {@code removed} is absent while the payment counts (ADR-162).
   */
  public record DepositItem(
      long id,
      String registration,
      String amount,
      String method,
      Instant reservedAt,
      String recordedByName,
      long version,
      List<DepositCorrection> corrections,
      List<Instant> emailReports,
      DepositRemoval removed) {}

  /** ADR-162: who took a deposit off the lead, when and why. */
  public record DepositRemoval(Instant at, String byName, String reason) {}

  /** ADR-146: one correction of a typed deposit: who, when, why, and what it said before. */
  public record DepositCorrection(
      Instant at,
      String byName,
      String reason,
      String oldAmount,
      String oldMethod,
      String newAmount,
      String newMethod) {}

  /**
   * ADR-145: the latest payment recorded on a lead, whatever its stage, and its next viewing and
   * handover from today on; each absent when there is none. A stage does not ask for these twice.
   * {@code neededForWon} is what must still be paid before the lead can be Won, as a money string;
   * absent when enough is recorded (ADR-148).
   */
  public record OnRecord(
      ReservationItem deposit, BookedItem viewing, BookedItem handover, String neededForWon) {}

  /** A booking already in the diary: when, and the person it is with. */
  public record BookedItem(Instant dueAt, Instant endsAt, String responsibleName) {}

  /** One registration on a lead (ADR-134); {@code primary} is the lead's own registration. */
  public record RegistrationItem(
      String vrm, boolean primary, String origin, Instant addedAt, String addedByName) {}

  public record AddRegistrationRequest(String vrm, boolean primary) {}

  /** EP-LBC-027: the registration, already on the lead, that becomes its primary. */
  public record ChoosePrimaryRequest(String registration) {}

  /**
   * EP-LBC-028 (ADR-135): an earlier enquiry of the same customer, readable from a later lead by
   * whoever may see that lead. {@code openable} says whether the caller may open it as a lead.
   */
  public record PreviousEnquiry(
      String publicId,
      Instant createdAt,
      String sourceCode,
      String vehicleRegistration,
      List<String> registrations,
      List<SourceTouchItem> sourceTouches,
      String stageLabel,
      String outcome,
      Instant closedAt,
      String lostReason,
      String lostNote,
      String assignedUserName,
      boolean openable,
      List<StatusChange> statusChanges,
      List<AssignmentItem> assignments,
      List<MessageItem> messages,
      // ADR-146: its payments with their corrections, which its status changes do not show.
      List<DepositItem> deposits) {}

  /** A stage change of an earlier enquiry, with its labels and who made it. */
  public record StatusChange(
      String fromStageLabel,
      String toStageLabel,
      Instant at,
      String actorName,
      String reason,
      // ADR-145: what was written about the contact, on a move into Commu. Started.
      String note) {}

  public record CreateLeadRequest(
      String firstName,
      String lastName,
      String email,
      String phone,
      String sourceCode,
      String vehicleRegistration,
      CustomerExtras extras) {}

  /**
   * More about the customer, given with a staff enquiry (client 17 Dec). They only fill what the
   * customer record does not hold yet: a recorded detail is never overwritten from here.
   */
  public record CustomerExtras(
      String title,
      String middleName,
      String companyName,
      String telephone,
      String addressLine1,
      String addressLine2,
      String city,
      String county,
      String postcode) {}

  /**
   * EP-LBC-004. The stage a lead lands in may ask for details, kept with the move (ADR-145): how
   * the customer was contacted, what was paid, or when they are booked in.
   */
  public record MoveStageRequest(
      String stageCode, ContactMade contact, DepositPaid deposit, StageBooking booking) {}

  /** Into Commu. Started: one or more of EMAIL, SMS, WHATSAPP and CALL, and an optional note. */
  public record ContactMade(
      @jakarta.validation.constraints.Size(max = 4) List<String> channels,
      @jakarta.validation.constraints.Size(max = 1000) String note) {}

  /**
   * Into Reserved / Deposit, and into Handover or Won when money is taken then: any amount above
   * £0, and CARD_MACHINE, BANK_TRANSFER, STRIPE_LINK or CASH. {@code paymentsSeen} is how many
   * payments the pop-up showed as recorded; it is refused when the lead has another number by now
   * (ADR-162).
   */
  public record DepositPaid(
      @jakarta.validation.constraints.NotNull
          @jakarta.validation.constraints.DecimalMin(
              value = "0",
              inclusive = false,
              message = "must be more than £0")
          @jakarta.validation.constraints.Digits(
              integer = 10,
              fraction = 2,
              message = "must be pounds and pence")
          java.math.BigDecimal amount,
      @jakarta.validation.constraints.Size(max = 20) String method,
      Integer paymentsSeen) {}

  /**
   * EP-LBC-033 (ADR-146): what a deposit typed in by hand should have said, and why it is changed.
   * {@code version} is the deposit's, so that one correction never overwrites another.
   */
  public record CorrectDepositRequest(
      @jakarta.validation.constraints.NotNull
          @jakarta.validation.constraints.DecimalMin(
              value = "0",
              inclusive = false,
              message = "must be more than £0")
          @jakarta.validation.constraints.Digits(
              integer = 10,
              fraction = 2,
              message = "must be pounds and pence")
          java.math.BigDecimal amount,
      @jakarta.validation.constraints.Size(max = 20) String method,
      @jakarta.validation.constraints.Size(max = 500) String reason,
      @jakarta.validation.constraints.NotNull Long version) {}

  /**
   * EP-LBC-037 (ADR-162): why a deposit is taken off the lead; {@code version} is the deposit's, so
   * that nobody removes figures they have not seen.
   */
  public record RemoveDepositRequest(
      @jakarta.validation.constraints.Size(max = 500) String reason,
      @jakarta.validation.constraints.NotNull Long version) {}

  /** Into Viewing or Handover: when it is; without an end it is one moment in the diary. */
  public record StageBooking(
      @jakarta.validation.constraints.NotNull Instant dueAt, Instant endsAt) {}

  public record MarkLostRequest(String reasonCode, String note) {}

  public record AssignLeadRequest(Long userId, String reason) {}

  /** A choice offered on the lead screens: a code and what staff read. */
  public record Option(String code, String label) {}

  /** A colleague a lead can be assigned to. */
  public record Assignee(long id, String name) {}

  /**
   * What the lead screens offer (EP-LBC-007): the stages of the lead board, the active lost
   * reasons, and, only for a user who may assign, the colleagues who can hold a lead.
   */
  /** EP-LBC-011 (ADR-103): automatic assignment for the caller's dealership. */
  public record AssignmentStatus(
      String mode,
      int maxOpenLeads,
      long version,
      int checkEveryMinutes,
      String lastRunAt,
      Integer lastRunAssigned,
      int waiting,
      String waitingReason,
      List<AssignmentStaff> staff,
      boolean canConfigure) {}

  /** A salesperson automatic assignment may choose, with their open leads. */
  /** {@code onLeave}: on leave today, so automatic assignment skips them (ADR-110). */
  public record AssignmentStaff(
      long userId, String name, int openLeads, boolean full, boolean onLeave) {}

  /** EP-LBC-012. */
  public record AssignmentUpdate(String mode, Integer maxOpenLeads, Long version) {}

  public record LeadOptions(
      List<Option> stages,
      List<Option> lostReasons,
      @com.fasterxml.jackson.annotation.JsonInclude(
              com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
          List<Assignee> assignees,
      /** The active lead sources, for a choice wherever a source is picked (client 17 Dec). */
      List<Option> sources) {}

  private CrmDtos() {}

  /**
   * EP-LBC-014/015 (ADR-105): the caller's own default Leads view; chosen is false for a default.
   */
  public record Preferences(String leadView, boolean chosen) {}

  // ---------- Follow-ups and My day (ADR-106) ----------

  /** EP-ACT-001: one follow-up. overdue and remindAt are computed by the server. */
  public record ActivityItem(
      long id,
      String leadPublicId,
      String leadName,
      String vehicleRegistration,
      String typeCode,
      String typeLabel,
      String subject,
      java.time.Instant dueAt,
      int reminderMinutes,
      java.time.Instant remindAt,
      long responsibleUserId,
      String responsibleName,
      String status,
      boolean overdue,
      java.time.Instant completedAt,
      String outcome,
      String cancelReason,
      long version,
      // ADR-137 (Schedule): the customer, the booking's end, its words, the vehicle, whether the
      // customer comes in, the arrival reception recorded, and who booked it.
      String customerPublicId,
      java.time.Instant endsAt,
      String description,
      String vehicleDescription,
      boolean onPremises,
      java.time.Instant arrivedAt,
      String arrivedByName,
      String createdByName) {}

  /**
   * EP-ACT-002. One of leadPublicId and customerPublicId is required; a booking on a customer goes
   * onto their open lead when they have one (ADR-137). subject defaults to the type's label; the
   * vehicle defaults to the lead's primary registration; reminderMinutes and responsibleUserId are
   * optional.
   */
  public record ScheduleActivityRequest(
      String leadPublicId,
      String customerPublicId,
      @jakarta.validation.constraints.NotBlank String typeCode,
      @jakarta.validation.constraints.Size(max = 200) String subject,
      @jakarta.validation.constraints.NotNull java.time.Instant dueAt,
      java.time.Instant endsAt,
      @jakarta.validation.constraints.Size(max = 2000) String description,
      @jakarta.validation.constraints.Size(max = 12) String vehicleRegistration,
      @jakarta.validation.constraints.Size(max = 160) String vehicleDescription,
      @jakarta.validation.constraints.Min(0) @jakarta.validation.constraints.Max(10080)
          Integer reminderMinutes,
      Long responsibleUserId) {}

  /** EP-ACT-003. endsAt, when absent, keeps the booking's length (ADR-137). */
  public record UpdateActivityRequest(
      @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 200)
          String subject,
      @jakarta.validation.constraints.NotNull java.time.Instant dueAt,
      @jakarta.validation.constraints.NotNull
          @jakarta.validation.constraints.Min(0)
          @jakarta.validation.constraints.Max(10080)
          Integer reminderMinutes,
      @jakarta.validation.constraints.NotNull Long version,
      java.time.Instant endsAt,
      // ADR-139 (client 24 Dec): why it changed, required for a vehicle handover; the notes and
      // the vehicle, each left as they are when absent (blank clears the notes).
      @jakarta.validation.constraints.Size(max = 500) String reason,
      @jakarta.validation.constraints.Size(max = 2000) String description,
      @jakarta.validation.constraints.Size(max = 12) String vehicleRegistration) {}

  /** EP-ACT-012 (ADR-139): one recorded edit of a booking, newest first. */
  public record ActivityEdit(
      java.time.Instant editedAt,
      String editedByName,
      String reason,
      java.time.Instant oldDueAt,
      java.time.Instant newDueAt,
      java.time.Instant oldEndsAt,
      java.time.Instant newEndsAt,
      String oldVehicleRegistration,
      String newVehicleRegistration,
      String oldSubject,
      String newSubject,
      boolean descriptionChanged) {}

  /** EP-ACT-004. */
  public record CompleteActivityRequest(
      @jakarta.validation.constraints.Size(max = 255) String outcome,
      // ADR-149: a call the customer did not answer; absent means they did.
      Boolean noAnswer) {}

  /** EP-ACT-005: the reason is required (ACT-R-7). */
  public record CancelActivityRequest(
      @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 255)
          String reason) {}

  /** The types, and who may be made responsible (empty for a salesperson). */
  public record ActivityOptions(
      List<Option> types, List<Assignee> responsible, List<String> onPremisesTypes) {}

  /**
   * EP-ACT-008 (ADR-137): another open booking of the same car that overlaps the times asked about.
   * Only the type, the times and the person it is with: never the other customer.
   */
  /**
   * EP-ACT-011 (ADR-137): a customer reception may book, with their open lead's primary car when
   * they have one.
   */
  public record DiaryCustomer(
      String publicId, String name, String phone, String email, String vehicleRegistration) {}

  public record VehicleClash(
      long id,
      String typeLabel,
      java.time.Instant dueAt,
      java.time.Instant endsAt,
      String responsibleName,
      // ADR-150: true when the times overlap; false for another viewing within 48 hours.
      boolean sameTime) {}

  public record StageCount(String code, String label, long count) {}

  /** EP-LBC-016, definitions in ADR-106. */
  public record MyDay(
      long userId,
      String userName,
      long openLeads,
      long newToday,
      long overdue,
      long dueToday,
      List<StageCount> byStage,
      List<ActivityItem> overdueAndToday,
      List<ActivityItem> upcoming) {}

  /** EP-LBC-017 (ADR-107): one source, its last automatic lead and whether it has gone quiet. */
  public record SourceHealth(
      String code,
      String label,
      java.time.Instant lastAutomaticLeadAt,
      long leadsLast7Days,
      Integer quietAfterHours,
      Integer effectiveHours,
      String status,
      int weight) {}

  /**
   * EP-LBC-019 (ADR-053): a source's weight band for automatic assignment, 1 lowest to 5 highest.
   */
  public record SourceWeightRequest(
      @jakarta.validation.constraints.NotNull
          @jakarta.validation.constraints.Min(1)
          @jakarta.validation.constraints.Max(5)
          Integer weight) {}

  /** EP-LBC-018: null returns to the default, 0 stops watching. */
  public record SourceWindowRequest(
      @jakarta.validation.constraints.Min(0) @jakarta.validation.constraints.Max(720)
          Integer quietAfterHours) {}
}
