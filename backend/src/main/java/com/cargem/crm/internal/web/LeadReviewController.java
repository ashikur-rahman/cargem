package com.cargem.crm.internal.web;

import com.cargem.crm.api.CrmDtos;
import com.cargem.crm.internal.service.LeadReviewService;
import com.cargem.identity.api.Permissions;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The 48-hour lead review (ADR-118, MD-07). Only the people who assign leads see or record it; a
 * salesperson is never shown that their lead is under review by this endpoint.
 */
@RestController
@RequestMapping("/api/v1/crm")
public class LeadReviewController {

  private final LeadReviewService reviews;

  public LeadReviewController(LeadReviewService reviews) {
    this.reviews = reviews;
  }

  /** EP-LBC-021: leads held 48 hours or more without reaching Reserved / Deposit. */
  @GetMapping("/lead-reviews")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_ASSIGN_LEAD + "')")
  public List<CrmDtos.ReviewDueItem> due() {
    return reviews.due();
  }

  /** EP-LBC-022: record that a manager reviewed the lead. Nothing is reassigned. */
  @PostMapping("/leads/{publicId}/review")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_ASSIGN_LEAD + "')")
  public ResponseEntity<Void> review(
      @PathVariable String publicId,
      @Valid @RequestBody(required = false) CrmDtos.ReviewLeadRequest body) {
    reviews.review(publicId, body == null ? null : body.note());
    return ResponseEntity.noContent().build();
  }
}
