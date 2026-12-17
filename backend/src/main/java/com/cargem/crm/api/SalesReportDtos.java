package com.cargem.crm.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Sales performance and analytics (ADR-108, FR-CRM-075). Every figure is computed by the server.
 */
public final class SalesReportDtos {

  private SalesReportDtos() {}

  /** The period a figure covers: London dates, both inclusive. */
  public record Period(LocalDate from, LocalDate to) {}

  /** An id and a label for a filter choice. */
  public record Choice(String id, String label) {}

  /** The choices the shared filter bar offers. */
  public record FilterOptions(List<Choice> salespeople, List<Choice> teams, List<Choice> sources) {}

  /** Section 1: one salesperson's open leads now. */
  public record PersonCount(long userId, String name, long count) {}

  /** Section 1, with what is left outside the bars so the figures add up. */
  public record Workload(
      List<PersonCount> people, long salespeopleTotal, long unassigned, long otherStaff) {}

  /** Sections 2 and 3: one stage, with its share of the total to one decimal place. */
  public record StageSlice(String code, String label, long count, String percent) {}

  public record StageBreakdown(List<StageSlice> stages, long total) {}

  /** Section 5. Percentages are of {@code total} and are null when it is zero. */
  public record Outcomes(
      long sold, long lost, long total, String soldPercent, String lostPercent) {}

  /** EP-CRPT-001: sections 1, 2 and 5 from one moment. */
  public record Overview(
      Period period,
      Instant generatedAt,
      Workload workload,
      StageBreakdown stages,
      Outcomes outcomes,
      FilterOptions options,
      List<ReasonCount> lostReasons,
      List<SourceOutcome> bySource) {}

  /** Why leads were lost in the period (client 17 Dec, "why we lose"). */
  public record ReasonCount(String label, long count, String percent) {}

  /** Sold and lost in the period by lead source (client 17 Dec, "won by source"). */
  public record SourceOutcome(String label, long sold, long lost) {}

  /** EP-CRPT-002: section 3. */
  public record PersonPipeline(
      long userId, String name, StageBreakdown stages, Instant generatedAt) {}

  /**
   * A lead behind a figure (EP-CRPT-003, EP-CRPT-005). Contact details are absent, not null,
   * without {@code customers.view}. {@code lastActionAt} is the latest salesperson action, null
   * when none.
   */
  public record ReportLead(
      String publicId,
      String customerName,
      @JsonInclude(JsonInclude.Include.NON_NULL) String phone,
      @JsonInclude(JsonInclude.Include.NON_NULL) String email,
      String vehicleVrm,
      String sourceLabel,
      String stageLabel,
      Long assignedUserId,
      String assignedUserName,
      Instant createdAt,
      Instant wonAt,
      Instant lostAt,
      Instant lastActionAt,
      String lastActionKind) {}

  public record ReportLeadPage(
      List<ReportLead> data, int page, int size, long total, int totalPages, Instant generatedAt) {}

  /** Section 6: one salesperson's month. */
  public record MonthlyRow(
      long userId, String name, String team, long assigned, long won, long lost, long inProgress) {}

  /** Section 6 totals: a reassigned lead is counted once in {@code assigned}. */
  public record MonthlyTotals(long assigned, long won, long lost, long inProgress) {}

  /** EP-CRPT-004. {@code inProgressAt} is the end of the month, or now for the current month. */
  public record Monthly(
      int year,
      int month,
      Period period,
      Instant inProgressAt,
      List<MonthlyRow> rows,
      MonthlyTotals totals,
      Instant generatedAt) {}
}
