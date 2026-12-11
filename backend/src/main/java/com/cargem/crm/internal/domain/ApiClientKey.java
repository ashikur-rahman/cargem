package com.cargem.crm.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

/** One key per row so rotation is an insert plus a revocation, never an update in place. */
@Entity
@Table(name = "api_client_keys")
public class ApiClientKey {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "client_id", nullable = false)
  private ApiClient client;

  @Column(name = "key_prefix", nullable = false, length = 16)
  private String keyPrefix;

  @Column(name = "key_hash", nullable = false, length = 64)
  private String keyHash;

  @Column(length = 80)
  private String label;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt = Instant.now();

  @Column(name = "last_used_at")
  private Instant lastUsedAt;

  @Column(name = "revoked_at")
  private Instant revokedAt;

  protected ApiClientKey() {
    // for JPA
  }

  public ApiClientKey(
      ApiClient client, String keyPrefix, String keyHash, String label, Instant now) {
    this.client = client;
    this.keyPrefix = keyPrefix;
    this.keyHash = keyHash;
    this.label = label;
    this.createdAt = now;
  }

  public void touch(Instant now) {
    this.lastUsedAt = now;
  }

  public Long getId() {
    return id;
  }

  public ApiClient getClient() {
    return client;
  }

  public String getKeyPrefix() {
    return keyPrefix;
  }

  public String getKeyHash() {
    return keyHash;
  }

  public String getLabel() {
    return label;
  }

  public Instant getRevokedAt() {
    return revokedAt;
  }
}
