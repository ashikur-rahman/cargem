package com.cargem.integration.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import org.hibernate.annotations.TenantId;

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

  public Long getId() {
    return id;
  }

  public String getCode() {
    return code;
  }
}
