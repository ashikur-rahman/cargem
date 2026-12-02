package com.cargem.platform.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

/**
 * A runtime setting.
 *
 * <p>Business values that are still awaiting approval (OD-003, OD-004, OD-005) live here with
 * {@code pendingApproval = true}. Reading one is legitimate — the application needs a number to
 * operate — but the flag travels with the value so nothing can mistake it for a settled rule.
 */
@Entity
@Table(name = "system_settings")
public class SystemSetting {

  @Id
  @Column(name = "key", nullable = false, length = 80)
  private String key;

  @Column(name = "value", nullable = false, columnDefinition = "text")
  private String value;

  @Column(name = "value_type", nullable = false, length = 16)
  private String valueType;

  @Column(name = "category", nullable = false, length = 32)
  private String category;

  @Column(name = "description", nullable = false, length = 255)
  private String description;

  @Column(name = "is_secret", nullable = false)
  private boolean secret;

  @Column(name = "pending_approval", nullable = false)
  private boolean pendingApproval;

  @Column(name = "decision_ref", length = 16)
  private String decisionRef;

  @Column(name = "approved_by")
  private Long approvedBy;

  @Column(name = "approved_at")
  private Instant approvedAt;

  @Column(name = "updated_by")
  private Long updatedBy;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt = Instant.now();

  @Version
  @Column(name = "version", nullable = false)
  private long version;

  protected SystemSetting() {
    // for JPA
  }

  public String getKey() {
    return key;
  }

  public String getValue() {
    return value;
  }

  public String getValueType() {
    return valueType;
  }

  public String getCategory() {
    return category;
  }

  public String getDescription() {
    return description;
  }

  public boolean isSecret() {
    return secret;
  }

  public boolean isPendingApproval() {
    return pendingApproval;
  }

  public String getDecisionRef() {
    return decisionRef;
  }

  public Instant getApprovedAt() {
    return approvedAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public long getVersion() {
    return version;
  }

  /** Update the value. Approval state is cleared: a changed value is a new, unapproved position. */
  public void update(String newValue, Long actorId, Instant now) {
    this.value = newValue;
    this.updatedBy = actorId;
    this.updatedAt = now;
    if (this.pendingApproval) {
      // Still awaiting a decision; a new interim value is still pending.
      this.approvedAt = null;
      this.approvedBy = null;
    }
  }

  /** Governance action: a decision owner has approved this value as a settled rule. */
  public void approve(Long actorId, Instant now) {
    this.pendingApproval = false;
    this.approvedBy = actorId;
    this.approvedAt = now;
    this.updatedBy = actorId;
    this.updatedAt = now;
  }
}
