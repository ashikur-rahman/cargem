package com.cargem.identity.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** One authentication attempt, successful or not. Never contains a password. */
@Entity
@Table(name = "login_attempts")
public class LoginAttempt {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  /** What was typed at sign-in — a username or an address. Not necessarily an email. */
  @Column(name = "identifier_attempted", nullable = false, columnDefinition = "citext")
  private String identifierAttempted;

  @Column(name = "user_id")
  private Long userId;

  @JdbcTypeCode(SqlTypes.INET)
  @Column(name = "ip_address", nullable = false, columnDefinition = "inet")
  private String ipAddress;

  @Column(name = "user_agent", length = 400)
  private String userAgent;

  @Column(name = "successful", nullable = false)
  private boolean successful;

  @Column(name = "failure_reason", length = 40)
  private String failureReason;

  @Column(name = "occurred_at", nullable = false)
  private Instant occurredAt = Instant.now();

  protected LoginAttempt() {
    // for JPA
  }

  public LoginAttempt(
      String identifierAttempted,
      Long userId,
      String ipAddress,
      String userAgent,
      boolean successful,
      String failureReason,
      Instant occurredAt) {
    this.identifierAttempted = identifierAttempted;
    this.userId = userId;
    this.ipAddress = ipAddress;
    this.userAgent = userAgent;
    this.successful = successful;
    this.failureReason = failureReason;
    this.occurredAt = occurredAt;
  }

  public String getIdentifierAttempted() {
    return identifierAttempted;
  }

  public boolean isSuccessful() {
    return successful;
  }

  public Instant getOccurredAt() {
    return occurredAt;
  }
}
