package com.cargem.crm.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import org.hibernate.annotations.TenantId;

/**
 * A column on the lead or deal board.
 *
 * <p>There is deliberately no {@code LOST} stage: a loss is a terminal outcome on the lead
 * (ADR-082), so the stage it was lost <em>from</em> stays answerable.
 *
 * <p>The stage owns its SLA (ADR-084): {@code maxDays} is the single number behind the board's
 * days-in-stage chip, the stuck-lead report and the breach alert.
 */
@Entity
@Table(name = "pipeline_stages")
public class PipelineStage {

  /** The dealership this row belongs to. Hibernate writes and filters it (ADR-096). */
  @TenantId
  @Column(name = "dealership_id", nullable = false, updatable = false)
  private Long dealershipId;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "board", nullable = false, length = 8)
  private String board;

  @Column(name = "code", nullable = false, length = 32)
  private String code;

  @Column(name = "label", nullable = false, length = 80)
  private String label;

  @Column(name = "position", nullable = false)
  private short position;

  @Column(name = "probability", nullable = false)
  private BigDecimal probability = BigDecimal.ZERO;

  @Column(name = "max_days")
  private Short maxDays;

  @Column(name = "warning_days", nullable = false)
  private short warningDays;

  @Column(name = "notifications_enabled", nullable = false)
  private boolean notificationsEnabled = true;

  @Column(name = "is_terminal", nullable = false)
  private boolean terminal;

  @Column(name = "is_active", nullable = false)
  private boolean active = true;

  @Column(name = "retired_at")
  private Instant retiredAt;

  protected PipelineStage() {
    // for JPA
  }

  public Long getId() {
    return id;
  }

  public String getBoard() {
    return board;
  }

  public String getCode() {
    return code;
  }

  public String getLabel() {
    return label;
  }

  public short getPosition() {
    return position;
  }

  public BigDecimal getProbability() {
    return probability;
  }

  public Short getMaxDays() {
    return maxDays;
  }

  public short getWarningDays() {
    return warningDays;
  }

  public boolean isNotificationsEnabled() {
    return notificationsEnabled;
  }

  public boolean isTerminal() {
    return terminal;
  }

  public boolean isActive() {
    return active;
  }

  public Instant getRetiredAt() {
    return retiredAt;
  }

  public Long getDealershipId() {
    return dealershipId;
  }
}
