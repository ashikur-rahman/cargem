package com.cargem.integration.internal.domain;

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
 * One received item, whatever happened to it (INT-R-20/21/33). The original is kept in {@code
 * rawPayload}; {@code externalRef} (the Message-ID for email) makes a re-delivery a no-op.
 */
@Entity
@Table(name = "integration_ingestion")
public class IngestionItem {

  public enum State {
    IMPORTED,
    NEEDS_REVIEW,
    FAILED,
    /** Confirmed non-sales: deleted from the review list after a person read it (ADR-109). */
    IGNORED
  }

  @TenantId
  @Column(name = "dealership_id", nullable = false, updatable = false)
  private Long dealershipId;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "connector_id", nullable = false, updatable = false)
  private Long connectorId;

  @Column(name = "external_ref", nullable = false, length = 255, updatable = false)
  private String externalRef;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "raw_payload", nullable = false, updatable = false)
  private String rawPayload;

  @Column(name = "is_finance", nullable = false)
  private boolean finance;

  @Column(name = "received_at", nullable = false, updatable = false)
  private Instant receivedAt;

  @Column(nullable = false, length = 14)
  private String state;

  @Column(name = "failure_detail", length = 40)
  private String failureDetail;

  /** When the system cleared it from the review list (ADR-150); null when a person deleted it. */
  @Column(name = "system_cleared_at")
  private Instant systemClearedAt;

  @Column(name = "parser_source", length = 40)
  private String parserSource;

  @Column(name = "format_key", length = 40)
  private String formatKey;

  @Column(name = "lead_id")
  private Long leadId;

  @Column(name = "lead_public_id")
  private java.util.UUID leadPublicId;

  @Column(name = "lead_outcome", length = 10)
  private String leadOutcome;

  @Column(name = "lead_source_code", length = 40)
  private String leadSourceCode;

  @Column(name = "customer_match", length = 10)
  private String customerMatch;

  @Column(nullable = false)
  private int attempts = 1;

  /** {@code EMAIL} (the email intake) or {@code API} (the lead API gateway, ADR-132). */
  @Column(nullable = false, length = 8, updatable = false)
  private String channel = CHANNEL_EMAIL;

  /** From a provider's sandbox: its lead is a sandbox lead (LI-R-23). */
  @Column(nullable = false, updatable = false)
  private boolean sandbox;

  public static final String CHANNEL_EMAIL = "EMAIL";
  public static final String CHANNEL_API = "API";

  protected IngestionItem() {
    // for JPA
  }

  public IngestionItem(Long connectorId, String externalRef, String rawPayload, Instant now) {
    this.connectorId = connectorId;
    this.externalRef = externalRef;
    this.rawPayload = rawPayload;
    this.receivedAt = now;
    this.state = State.NEEDS_REVIEW.name();
  }

  /** A provider record received through the lead API gateway (ADR-132). */
  public static IngestionItem fromProvider(
      Long connectorId, String externalRef, String rawPayload, boolean sandbox, Instant now) {
    IngestionItem item = new IngestionItem(connectorId, externalRef, rawPayload, now);
    item.channel = CHANNEL_API;
    item.sandbox = sandbox;
    return item;
  }

  public String getChannel() {
    return channel;
  }

  public boolean isSandbox() {
    return sandbox;
  }

  /** ADR-113: a sender address containing "finance", in the name or the domain. */
  public static boolean financeSender(String address) {
    return address != null && address.toLowerCase(java.util.Locale.ROOT).contains("finance");
  }

  /** Shown under Finance emails, not the main list (ADR-113). */
  public void markFinance(boolean finance) {
    this.finance = finance;
  }

  public boolean isFinance() {
    return finance;
  }

  /** Another attempt at the stored original (INT-R-35, §6): only an item without a lead. */
  public void retried() {
    this.attempts++;
  }

  public int getAttempts() {
    return attempts;
  }

  public void review(String reason, String parserSource, String formatKey) {
    this.state = State.NEEDS_REVIEW.name();
    this.failureDetail = reason;
    this.parserSource = parserSource;
    this.formatKey = formatKey;
  }

  /** Delete after review (EP-MAIL-007): kept, but out of the worklist. */
  public void dismiss() {
    this.state = State.IGNORED.name();
  }

  public void fail(String reason) {
    this.state = State.FAILED.name();
    this.failureDetail = reason;
    this.parserSource = null;
    this.formatKey = null;
  }

  public void imported(
      String parserSource,
      String formatKey,
      long leadId,
      java.util.UUID leadPublicId,
      String outcome,
      String leadSourceCode,
      String customerMatch) {
    this.state = State.IMPORTED.name();
    this.failureDetail = null;
    this.parserSource = parserSource;
    this.formatKey = formatKey;
    this.leadId = leadId;
    this.leadPublicId = leadPublicId;
    this.leadOutcome = outcome;
    this.leadSourceCode = leadSourceCode;
    this.customerMatch = customerMatch;
  }

  public Long getId() {
    return id;
  }

  public String getExternalRef() {
    return externalRef;
  }

  public Long getConnectorId() {
    return connectorId;
  }

  public String getState() {
    return state;
  }

  public boolean isClearedBySystem() {
    return systemClearedAt != null && State.IGNORED.name().equals(state);
  }

  public String getFailureDetail() {
    return failureDetail;
  }

  public String getParserSource() {
    return parserSource;
  }

  public String getFormatKey() {
    return formatKey;
  }

  public Long getLeadId() {
    return leadId;
  }

  public java.util.UUID getLeadPublicId() {
    return leadPublicId;
  }

  public String getLeadOutcome() {
    return leadOutcome;
  }

  public String getLeadSourceCode() {
    return leadSourceCode;
  }

  public String getCustomerMatch() {
    return customerMatch;
  }

  public Instant getReceivedAt() {
    return receivedAt;
  }

  public String getRawPayload() {
    return rawPayload;
  }
}
