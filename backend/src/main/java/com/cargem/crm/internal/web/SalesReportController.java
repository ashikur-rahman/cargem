package com.cargem.crm.internal.web;

import com.cargem.crm.api.SalesReportDtos;
import com.cargem.crm.internal.service.SalesReportService;
import com.cargem.crm.internal.service.SalesReportService.Filters;
import com.cargem.identity.api.Permissions;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Sales performance and analytics, EP-CRPT-001…005 (ADR-108). Read-only; every request needs both
 * capabilities, checked here and independent of what the screen shows.
 */
@RestController
@RequestMapping("/api/v1/crm/reports")
public class SalesReportController {

  private static final String ACCESS =
      "hasAuthority('"
          + Permissions.CRM_ASSIGN_LEAD
          + "') and hasAuthority('"
          + Permissions.REPORTS_VIEW
          + "')";

  private final SalesReportService reports;

  public SalesReportController(SalesReportService reports) {
    this.reports = reports;
  }

  /** EP-CRPT-001: workload, leads by stage, sold versus lost, and the filter choices. */
  @GetMapping("/overview")
  @PreAuthorize(ACCESS)
  public SalesReportDtos.Overview overview(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(required = false) Long userId,
      @RequestParam(required = false) Long teamId,
      @RequestParam(required = false) String source) {
    return reports.overview(new Filters(from, to, userId, teamId, source));
  }

  /** EP-CRPT-002: one salesperson's open leads by stage. */
  @GetMapping("/pipeline")
  @PreAuthorize(ACCESS)
  public SalesReportDtos.PersonPipeline pipeline(
      @RequestParam long pipelineUserId, @RequestParam(required = false) String source) {
    return reports.pipeline(new Filters(null, null, null, null, source), pipelineUserId);
  }

  /** EP-CRPT-003: open leads with no salesperson action in the last 24 hours. */
  @GetMapping("/slow-leads")
  @PreAuthorize(ACCESS)
  public SalesReportDtos.ReportLeadPage slowLeads(
      @RequestParam(required = false) Long userId,
      @RequestParam(required = false) Long teamId,
      @RequestParam(required = false) String source,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return reports.slowLeads(new Filters(null, null, userId, teamId, source), page, size);
  }

  /** EP-CRPT-004: the monthly salesperson table. */
  @GetMapping("/monthly")
  @PreAuthorize(ACCESS)
  public SalesReportDtos.Monthly monthly(
      @RequestParam int year,
      @RequestParam int month,
      @RequestParam(required = false) Long userId,
      @RequestParam(required = false) Long teamId,
      @RequestParam(required = false) String source) {
    return reports.monthly(new Filters(null, null, userId, teamId, source), year, month);
  }

  /** EP-CRPT-005: the leads behind a figure, by the same definition. */
  @GetMapping("/leads")
  @PreAuthorize(ACCESS)
  public SalesReportDtos.ReportLeadPage leads(
      @RequestParam String metric,
      @RequestParam(required = false) String stage,
      @RequestParam(required = false) Integer year,
      @RequestParam(required = false) Integer month,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(required = false) Long userId,
      @RequestParam(required = false) Long teamId,
      @RequestParam(required = false) String source,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return reports.leads(
        new Filters(from, to, userId, teamId, source), metric, stage, year, month, page, size);
  }
}
