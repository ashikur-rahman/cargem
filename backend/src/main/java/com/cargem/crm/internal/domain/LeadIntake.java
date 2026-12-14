package com.cargem.crm.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.TenantId;
import org.hibernate.type.SqlTypes;

/**
 * The audit and idempotency record for one inbound push. The lead is the business outcome; this row
 * is what makes a retry safe and a disputed delivery explainable (ADR-092).
 */
@Entity
@Table(name = "lead_intake")
public class LeadIntake {

  /** The dealership this row belongs to. Hibernate writes and filters it (ADR-096). */
  @TenantId
  @Column(name = "dealership_id", nullable = false, updatable = false)
  private Long dealershipId;

  public enum Status {
    CREATED,
    DUPLICATE,
    REJECTED,
    FAILED
  }

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "client_id", nullable = false)
  private long clientId;

  @Column(name = "external_ref", nullable = false, length = 120)
  private String externalRef;

  @Column(name = "idempotency_key", length = 120)
  private String idempotencyKey;

  // V18 declares CHAR(64); mapped as CHAR so schema validation matches the applied migration.
  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "request_hash", nullable = false, length = 64)
  private String requestHash;

  @Column(nullable = false)
  private String payload;

  @Column(nullable = false, length = 16)
  private String status;

  @Column(name = "lead_id")
  private Long leadId;

  @Column(nullable = false)
  private boolean sandbox;

  @Column(name = "received_at", nullable = false, updatable = false)
  private Instant receivedAt;

  @Column(name = "processed_at")
  private Instant processedAt;

  @Column(name = "error_code", length = 40)
  private String errorCode;

  protected LeadIntake() {
    // for JPA
  }

  public LeadIntake(
      long clientId,
      String externalRef,
      String idempotencyKey,
      String requestHash,
      String payload,
      Status status,
      Long leadId,
      boolean sandbox,
      Instant now) {
    this.clientId = clientId;
    this.externalRef = externalRef;
    this.idempotencyKey = idempotencyKey;
    this.requestHash = requestHash;
    this.payload = payload;
    this.status = status.name();
    this.leadId = leadId;
    this.sandbox = sandbox;
    this.receivedAt = now;
    this.processedAt = now;
  }

  public void fail(String errorCode, Instant now) {
    this.status = Status.FAILED.name();
    this.errorCode = errorCode;
    this.processedAt = now;
  }

  public boolean isSandbox() {
    return sandbox;
  }

  public Long getId() {
    return id;
  }

  public long getClientId() {
    return clientId;
  }

  public String getExternalRef() {
    return externalRef;
  }

  public String getRequestHash() {
    return requestHash;
  }

  public String getStatus() {
    return status;
  }

  public Long getLeadId() {
    return leadId;
  }

  public Instant getReceivedAt() {
    return receivedAt;
  }

  public Long getDealershipId() {
    return dealershipId;
  }
}
