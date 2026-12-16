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
      Instant createdAt) {}

  /** A column: its configuration plus the cards in it. */
  public record BoardColumn(
      String code, String label, short position, Short maxDays, long count, List<LeadCard> leads) {}

  public record LeadBoard(List<BoardColumn> columns, long totalOpen, Instant asOf) {}

  /** EP-LBC-008. */
  public record BoardVisibilityRequest(boolean hidden) {}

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
      String reason) {}

  public record AssignmentItem(
      Long fromUserId,
      Long toUserId,
      String assignmentType,
      String reason,
      Long actorUserId,
      Instant assignedAt,
      String fromUserName,
      String toUserName) {}

  /** One arrival from a source on this lead (INT-R-47). */
  public record SourceTouchItem(String sourceCode, String channel, Instant touchedAt) {}

  /** One enquiry of the same customer: every vehicle they asked about (LEAD-R-27). */
  public record EnquiryItem(
      String publicId,
      String vehicleRegistration,
      String sourceCode,
      String stageCode,
      boolean open,
      Instant createdAt) {}

  /**
   * The lead screen: customer, vehicle interest, communication and activity are separate endpoints.
   *
   * <p>{@code customerPublicId} is null when the enquiry had no phone or email ({@code
   * customerMatch} NONE) or matched more than one customer (AMBIGUOUS). {@code outcome} is set only
   * in the response to {@code POST /leads}: CREATED or ATTACHED.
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
      String outcome) {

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
          value);
    }
  }

  public record CreateLeadRequest(
      String firstName,
      String lastName,
      String email,
      String phone,
      String sourceCode,
      String vehicleRegistration) {}

  public record MoveStageRequest(String stageCode) {}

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
  public record AssignmentStaff(long userId, String name, int openLeads, boolean full) {}

  /** EP-LBC-012. */
  public record AssignmentUpdate(String mode, Integer maxOpenLeads, Long version) {}

  public record LeadOptions(
      List<Option> stages,
      List<Option> lostReasons,
      @com.fasterxml.jackson.annotation.JsonInclude(
              com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
          List<Assignee> assignees) {}

  private CrmDtos() {}

  /**
   * EP-LBC-014/015 (ADR-105): the caller's own default Leads view; chosen is false for a default.
   */
  public record Preferences(String leadView, boolean chosen) {}
}
