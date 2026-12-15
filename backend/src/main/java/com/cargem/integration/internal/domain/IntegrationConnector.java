package com.cargem.integration.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.TenantId;
import org.hibernate.type.SqlTypes;

/**
 * A connector of one dealership (ERD §6b.5, V22_8). Holds no secret: credentials are references.
 */
@Entity
@Table(name = "integration_connectors")
public class IntegrationConnector {

  @TenantId
  @Column(name = "dealership_id", nullable = false, updatable = false)
  private Long dealershipId;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 40, updatable = false)
  private String code;

  @Column(nullable = false, length = 40)
  private String provider;

  @Column(name = "connector_type", nullable = false, length = 12)
  private String connectorType;

  @Column(nullable = false, length = 12)
  private String status;

  @Column(name = "credential_ref", length = 120)
  private String credentialRef;

  /** Non-secret settings and the mailbox cursor, as JSON (ERD §6b.5). */
  @JdbcTypeCode(SqlTypes.JSON)
  @Column(nullable = false)
  private String config = "{}";

  @Column(name = "last_error", length = 255)
  private String lastError;

  @Column(name = "last_attempted_at")
  private Instant lastAttemptedAt;

  @Column(name = "last_successful_at")
  private Instant lastSuccessfulAt;

  @Version
  @Column(nullable = false)
  private long version;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  protected IntegrationConnector() {
    // for JPA
  }

  public IntegrationConnector(
      String code, String provider, String connectorType, String status, Instant now) {
    this.code = code;
    this.provider = provider;
    this.connectorType = connectorType;
    this.status = status;
    this.createdAt = now;
    this.updatedAt = now;
  }

  public void attempted(boolean succeeded, Instant now) {
    this.lastAttemptedAt = now;
    if (succeeded) {
      this.lastSuccessfulAt = now;
    }
    this.updatedAt = now;
  }

  /** A mailbox check ended: record when, whether it worked and, if not, why (INT-R-38). */
  public void checked(boolean succeeded, String error, String newConfig, Instant now) {
    attempted(succeeded, now);
    this.lastError = succeeded ? null : truncate(error);
    if (newConfig != null) {
      this.config = newConfig;
    }
  }

  public void describe(String status, String credentialRef, Instant now) {
    this.status = status;
    this.credentialRef = credentialRef;
    this.updatedAt = now;
  }

  private static String truncate(String value) {
    return value == null || value.length() <= 255 ? value : value.substring(0, 255);
  }

  public String getConfig() {
    return config;
  }

  public String getLastError() {
    return lastError;
  }

  public String getStatus() {
    return status;
  }

  public Instant getLastAttemptedAt() {
    return lastAttemptedAt;
  }

  public Instant getLastSuccessfulAt() {
    return lastSuccessfulAt;
  }

  public Long getId() {
    return id;
  }

  public String getCode() {
    return code;
  }
}
