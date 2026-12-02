package com.cargem.identity.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * A single-use token for password reset or account invitation.
 *
 * <p>Only the SHA-256 hash is stored. A database disclosure therefore does not yield usable links,
 * and the raw token exists only in the email that was sent.
 */
@Entity
@Table(name = "user_tokens")
public class UserToken {

  public enum Purpose {
    RESET,
    INVITE
  }

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "user_id", nullable = false)
  private Long userId;

  @Enumerated(EnumType.STRING)
  @Column(name = "purpose", nullable = false, length = 16)
  private Purpose purpose;

  @Column(name = "token_hash", nullable = false, length = 64)
  private String tokenHash;

  @Column(name = "expires_at", nullable = false)
  private Instant expiresAt;

  @Column(name = "used_at")
  private Instant usedAt;

  @JdbcTypeCode(SqlTypes.INET)
  @Column(name = "requested_ip", columnDefinition = "inet")
  private String requestedIp;

  @Column(name = "issued_by")
  private Long issuedBy;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt = Instant.now();

  protected UserToken() {
    // for JPA
  }

  public UserToken(
      Long userId,
      Purpose purpose,
      String tokenHash,
      Instant expiresAt,
      String requestedIp,
      Long issuedBy) {
    this.userId = userId;
    this.purpose = purpose;
    this.tokenHash = tokenHash;
    this.expiresAt = expiresAt;
    this.requestedIp = requestedIp;
    this.issuedBy = issuedBy;
  }

  public boolean isUsable(Instant now) {
    return usedAt == null && expiresAt.isAfter(now);
  }

  public void markUsed(Instant now) {
    this.usedAt = now;
  }

  public Long getId() {
    return id;
  }

  public Long getUserId() {
    return userId;
  }

  public Purpose getPurpose() {
    return purpose;
  }

  public String getTokenHash() {
    return tokenHash;
  }

  public Instant getExpiresAt() {
    return expiresAt;
  }

  public Instant getUsedAt() {
    return usedAt;
  }
}
