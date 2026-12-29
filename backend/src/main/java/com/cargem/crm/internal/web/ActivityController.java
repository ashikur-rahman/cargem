package com.cargem.crm.internal.web;

import com.cargem.crm.api.CrmDtos;
import com.cargem.crm.internal.service.ActivityService;
import com.cargem.identity.api.Permissions;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Follow-ups and Schedule (EP-ACT-001…010, ADR-106, ADR-137), My day (EP-LBC-016) and quiet sources
 * (ADR-107).
 */
@RestController
@RequestMapping("/api/v1/crm")
public class ActivityController {

  /** Book and work follow-ups: a salesperson's own, or (diary.use) anyone's, ADR-137. */
  private static final String BOOKS =
      "hasAnyAuthority('" + Permissions.CRM_MANAGE_ACTIVITY + "', '" + Permissions.DIARY_USE + "')";

  private static final String DIARY = "hasAuthority('" + Permissions.DIARY_USE + "')";

  /**
   * Told of arrivals: anyone a booking can be with, or every arrival (diary.arrival_alerts),
   * ADR-138.
   */
  private static final String ALERTED =
      "hasAnyAuthority('"
          + Permissions.CRM_MANAGE_ACTIVITY
          + "', '"
          + Permissions.DIARY_USE
          + "', '"
          + Permissions.DIARY_ARRIVAL_ALERTS
          + "')";

  private final ActivityService activities;
  private final com.cargem.crm.internal.service.SourceHealthService sources;

  public ActivityController(
      ActivityService activities, com.cargem.crm.internal.service.SourceHealthService sources) {
    this.activities = activities;
    this.sources = sources;
  }

  /** EP-LBC-017 (ADR-107): which lead sources have gone quiet. */
  @GetMapping("/source-health")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_ASSIGN_LEAD + "')")
  public List<CrmDtos.SourceHealth> sourceHealth() {
    return sources.list();
  }

  /** EP-LBC-018: a source's quiet window. */
  @org.springframework.web.bind.annotation.PutMapping("/source-health/{code}")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_CONFIGURE + "')")
  public List<CrmDtos.SourceHealth> setSourceWindow(
      @PathVariable String code, @Valid @RequestBody CrmDtos.SourceWindowRequest body) {
    return sources.setWindow(code, body.quietAfterHours());
  }

  /** EP-LBC-019 (ADR-053): a source's weight for automatic assignment. */
  @org.springframework.web.bind.annotation.PutMapping("/lead-sources/{code}/weight")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_CONFIGURE + "')")
  public List<CrmDtos.SourceHealth> setSourceWeight(
      @PathVariable String code, @Valid @RequestBody CrmDtos.SourceWeightRequest body) {
    return sources.setWeight(code, body.weight());
  }

  /** EP-ACT-001; customerPublicId lists a customer's bookings (ADR-137). */
  @GetMapping("/activities")
  @PreAuthorize(BOOKS)
  public List<CrmDtos.ActivityItem> list(
      @RequestParam(required = false) String leadPublicId,
      @RequestParam(required = false) String customerPublicId,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          Instant from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          Instant to,
      @RequestParam(required = false) Long userId) {
    return activities.list(leadPublicId, customerPublicId, status, from, to, userId);
  }

  /** The activity types, and who may be made responsible; part of EP-ACT-002. */
  @GetMapping("/activities/options")
  @PreAuthorize(BOOKS)
  public CrmDtos.ActivityOptions options() {
    return activities.options();
  }

  /** EP-ACT-002. */
  @PostMapping("/activities")
  @ResponseStatus(HttpStatus.CREATED)
  @PreAuthorize(BOOKS)
  public CrmDtos.ActivityItem schedule(@Valid @RequestBody CrmDtos.ScheduleActivityRequest body) {
    return activities.schedule(body);
  }

  /** EP-ACT-003. */
  @PatchMapping("/activities/{id}")
  @PreAuthorize(BOOKS)
  public CrmDtos.ActivityItem update(
      @PathVariable long id, @Valid @RequestBody CrmDtos.UpdateActivityRequest body) {
    return activities.update(id, body);
  }

  /** EP-ACT-012 (ADR-139): a booking's recorded edits, newest first. */
  @GetMapping("/activities/{id}/edits")
  @PreAuthorize(BOOKS)
  public java.util.List<CrmDtos.ActivityEdit> edits(@PathVariable long id) {
    return activities.edits(id);
  }

  /** EP-ACT-004. */
  @PostMapping("/activities/{id}/complete")
  @PreAuthorize(BOOKS)
  public CrmDtos.ActivityItem complete(
      @PathVariable long id,
      @Valid @RequestBody(required = false) CrmDtos.CompleteActivityRequest body) {
    return activities.complete(id, body);
  }

  /** EP-ACT-005. */
  @PostMapping("/activities/{id}/cancel")
  @PreAuthorize(BOOKS)
  public CrmDtos.ActivityItem cancel(
      @PathVariable long id, @Valid @RequestBody CrmDtos.CancelActivityRequest body) {
    return activities.cancel(id, body);
  }

  /** EP-ACT-006 (ADR-137): the shared diary, every booking of the dealership in a window. */
  @GetMapping("/diary")
  @PreAuthorize(DIARY)
  public List<CrmDtos.ActivityItem> diary(
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
      @RequestParam(required = false) String type) {
    return activities.diary(from, to, type);
  }

  /** EP-ACT-011 (ADR-137): find a customer to book from the diary. */
  @GetMapping("/diary/customers")
  @PreAuthorize(DIARY)
  public List<CrmDtos.DiaryCustomer> diaryCustomers(@RequestParam(required = false) String q) {
    return activities.findCustomers(q);
  }

  /** EP-ACT-007 (ADR-137): reception marks the customer arrived. */
  @PostMapping("/activities/{id}/arrived")
  @PreAuthorize(DIARY)
  public CrmDtos.ActivityItem arrived(@PathVariable long id) {
    return activities.arrived(id);
  }

  /**
   * EP-ACT-008 (ADR-137): open bookings of the same car at overlapping times, and for a viewing the
   * car's other viewings within 48 hours (ADR-150), to warn.
   */
  @GetMapping("/activities/vehicle-clashes")
  @PreAuthorize(BOOKS)
  public List<CrmDtos.VehicleClash> vehicleClashes(
      @RequestParam String registration,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          Instant to,
      @RequestParam(required = false) Long excludeId,
      @RequestParam(required = false) String type) {
    return activities.vehicleClashes(registration, from, to, excludeId, type);
  }

  /** EP-ACT-009 (ADR-137): the caller's customers who have arrived, not yet acknowledged. */
  @GetMapping("/arrivals")
  @PreAuthorize(ALERTED)
  public List<CrmDtos.ActivityItem> arrivals() {
    return activities.arrivals();
  }

  /** EP-ACT-010 (ADR-137): the caller has seen the arrival. */
  @PostMapping("/activities/{id}/arrival-seen")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @PreAuthorize(ALERTED)
  public void arrivalSeen(@PathVariable long id) {
    activities.arrivalSeen(id);
  }

  /** EP-LBC-016. */
  @GetMapping("/my-day")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_VIEW_LEAD + "')")
  public CrmDtos.MyDay myDay(@RequestParam(required = false) Long userId) {
    return activities.myDay(userId);
  }
}
