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
import org.hibernate.annotations.TenantId;

/**
 * The initial (or later) conversation entry. The schema predates the intake API; this is its first
 * writer.
 */
@Entity
@Table(name = "lead_messages")
public class LeadMessage {

  /** The dealership this row belongs to. Hibernate writes and filters it (ADR-096). */
  @TenantId
  @Column(name = "dealership_id", nullable = false, updatable = false)
  private Long dealershipId;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "lead_id", nullable = false)
  private Lead lead;

  @Column(nullable = false, length = 16)
  private String channel;

  @Column(nullable = false, length = 8)
  private String direction;

  @Column(length = 200)
  private String subject;

  @Column(nullable = false)
  private String body;

  @Column(name = "occurred_at", nullable = false)
  private Instant occurredAt;

  @Column(name = "send_status", nullable = false, length = 16)
  private String sendStatus = "LOGGED";

  @Column(name = "actor_user_id")
  private Long actorUserId;

  @Column(name = "failure_reason", length = 255)
  private String failureReason;

  protected LeadMessage() {
    // for JPA
  }

  public LeadMessage(
      Lead lead,
      String channel,
      String direction,
      String subject,
      String body,
      Instant occurredAt) {
    this.lead = lead;
    this.channel = channel;
    this.direction = direction;
    this.subject = subject;
    this.body = body;
    this.occurredAt = occurredAt;
  }

  public Long getId() {
    return id;
  }

  public Lead getLead() {
    return lead;
  }

  /** A message written by a member of staff (EP-LBC-010). */
  public static LeadMessage outbound(
      Lead lead,
      String channel,
      String subject,
      String body,
      Long actorUserId,
      String status,
      Instant now) {
    LeadMessage message = new LeadMessage(lead, channel, "OUTBOUND", subject, body, now);
    message.actorUserId = actorUserId;
    message.sendStatus = status;
    return message;
  }

  public void sent() {
    this.sendStatus = "SENT";
    this.failureReason = null;
  }

  public void failed(String reason) {
    this.sendStatus = "FAILED";
    String text = reason == null || reason.isBlank() ? "Not sent" : reason;
    this.failureReason = text.length() > 255 ? text.substring(0, 255) : text;
  }

  public String getChannel() {
    return channel;
  }

  public String getDirection() {
    return direction;
  }

  public String getSubject() {
    return subject;
  }

  public String getBody() {
    return body;
  }

  /** INT-R-50 clean-up only: the received email's text without its source's boilerplate. */
  public void replaceBody(String cleaned) {
    this.body = cleaned;
  }

  public Instant getOccurredAt() {
    return occurredAt;
  }

  public String getSendStatus() {
    return sendStatus;
  }

  public String getFailureReason() {
    return failureReason;
  }

  public Long getActorUserId() {
    return actorUserId;
  }

  public Long getDealershipId() {
    return dealershipId;
  }
}
