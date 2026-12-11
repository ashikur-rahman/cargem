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

/**
 * The initial (or later) conversation entry. The schema predates the intake API; this is its first
 * writer.
 */
@Entity
@Table(name = "lead_messages")
public class LeadMessage {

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
}
