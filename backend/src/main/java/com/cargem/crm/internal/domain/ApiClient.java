package com.cargem.crm.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.hibernate.annotations.TenantId;

/** A third-party system allowed to push leads (ADR-092). Bound to one tenant at creation. */
@Entity
@Table(name = "api_clients")
public class ApiClient {

  /** The dealership this row belongs to. Hibernate writes and filters it (ADR-096). */
  @TenantId
  @Column(name = "dealership_id", nullable = false, updatable = false)
  private Long dealershipId;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "public_id", nullable = false, updatable = false)
  private UUID publicId = UUID.randomUUID();

  @Column(nullable = false, length = 120)
  private String name;

  @Column(nullable = false, length = 200)
  private String scopes;

  @Column(nullable = false)
  private boolean sandbox;

  @Column(nullable = false)
  private boolean active = true;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt = Instant.now();

  @Column(name = "last_used_at")
  private Instant lastUsedAt;

  @Version
  @Column(nullable = false)
  private long version;

  protected ApiClient() {
    // for JPA
  }

  public ApiClient(String name, String scopes, boolean sandbox) {
    this.name = name;
    this.scopes = scopes;
    this.sandbox = sandbox;
  }

  public Set<String> scopeSet() {
    return Arrays.stream(scopes.split(","))
        .map(String::trim)
        .filter(s -> !s.isEmpty())
        .collect(Collectors.toUnmodifiableSet());
  }

  public void touch(Instant now) {
    this.lastUsedAt = now;
  }

  public Long getId() {
    return id;
  }

  public UUID getPublicId() {
    return publicId;
  }

  public String getName() {
    return name;
  }

  public String getScopes() {
    return scopes;
  }

  public boolean isSandbox() {
    return sandbox;
  }

  public boolean isActive() {
    return active;
  }

  public Instant getLastUsedAt() {
    return lastUsedAt;
  }

  public Long getDealershipId() {
    return dealershipId;
  }
}
