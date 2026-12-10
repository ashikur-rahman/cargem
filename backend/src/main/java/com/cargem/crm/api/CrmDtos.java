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
      String ageing) {}

  /** A column: its configuration plus the cards in it. */
  public record BoardColumn(
      String code, String label, short position, Short maxDays, long count, List<LeadCard> leads) {}

  public record LeadBoard(List<BoardColumn> columns, long totalOpen, Instant asOf) {}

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
      Instant assignedAt) {}

  /**
   * The lead screen: customer, vehicle interest, communication and activity are separate endpoints.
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
      List<AssignmentItem> assignments) {}

  public record CreateLeadRequest(
      String firstName, String lastName, String email, String phone, String sourceCode) {}

  public record MoveStageRequest(String stageCode) {}

  public record MarkLostRequest(String reasonCode, String note) {}

  public record AssignLeadRequest(Long userId, String reason) {}

  private CrmDtos() {}
}
