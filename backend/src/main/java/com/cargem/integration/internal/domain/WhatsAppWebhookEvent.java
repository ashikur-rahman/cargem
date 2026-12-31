package com.cargem.integration.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.TenantId;

/**
 * One call from Meta to the WhatsApp webhook (V22_70, ADR-160). Rows are added by {@code
 * WhatsAppWebhookEventRepository.add}. The body holds customers' messages, so it is left out here
 * and never logged or returned.
 */
@Entity
@Table(name = "whatsapp_webhook_events")
public class WhatsAppWebhookEvent {

  /** Saved, not handled yet. */
  public static final String RECEIVED = "RECEIVED";

  /** Sent for a WhatsApp number Cargem is not set up for. */
  public static final String UNKNOWN_NUMBER = "UNKNOWN_NUMBER";

  /** Its messages are on their customers. */
  public static final String PROCESSED = "PROCESSED";

  /** Given up after repeated tries; kept, and shown to administrators. */
  public static final String FAILED = "FAILED";

  @TenantId
  @Column(name = "dealership_id", nullable = false, updatable = false)
  private Long dealershipId;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 16)
  private String state;

  @Column(name = "received_at", nullable = false, updatable = false)
  private Instant receivedAt;

  protected WhatsAppWebhookEvent() {
    // for JPA
  }

  public Long getId() {
    return id;
  }

  public String getState() {
    return state;
  }

  public Instant getReceivedAt() {
    return receivedAt;
  }
}
