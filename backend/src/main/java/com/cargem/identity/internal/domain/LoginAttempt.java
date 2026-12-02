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

  @Column(name = "email_attempted", nullable = false, columnDefinition = "citext")
  private String emailAttempted;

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
      String emailAttempted,
      Long userId,
      String ipAddress,
      String userAgent,
      boolean successful,
      String failureReason,
      Instant occurredAt) {
    this.emailAttempted = emailAttempted;
    this.userId = userId;
    this.ipAddress = ipAddress;
    this.userAgent = userAgent;
    this.successful = successful;
    this.failureReason = failureReason;
    this.occurredAt = occurredAt;
  }

  public String getEmailAttempted() {
    return emailAttempted;
  }

  public boolean isSuccessful() {
    return successful;
  }

  public Instant getOccurredAt() {
    return occurredAt;
  }
}
