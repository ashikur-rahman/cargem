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
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.TenantId;

/**
 * One person's WhatsApp chat with one business number (V22_71, ADR-161). Its customer, once known,
 * changes only when a person moves the chat.
 */
@Entity
@Table(name = "whatsapp_conversations")
public class WhatsAppConversation {

  /** Meta lets a business write freely for this long after the customer's last message. */
  public static final Duration WINDOW = Duration.ofHours(24);

  /** Why a chat waits for a person. */
  public enum Hold {
    /** Two or more customers have the number. */
    AMBIGUOUS,
    /** WhatsApp hides the number and Cargem does not know the person. */
    NO_NUMBER,
    /** WhatsApp has given the number to someone else, so its old customer is not assumed. */
    NUMBER_REUSED
  }

  /** Where a chat stands that a person must look at (ADR-170). */
  public enum Intake {
    NEW,
    JUNK,
    BLOCKED
  }

  @TenantId
  @Column(name = "dealership_id", nullable = false, updatable = false)
  private Long dealershipId;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "public_id", nullable = false, updatable = false)
  private UUID publicId = UUID.randomUUID();

  @Column(name = "phone_number_id", nullable = false, updatable = false, length = 20)
  private String phoneNumberId;

  @Column(name = "customer_phone", length = 20)
  private String customerPhone;

  @Column(name = "former_phone", length = 20)
  private String formerPhone;

  @Column(name = "wa_user_id", length = 160)
  private String waUserId;

  @Column(name = "profile_name", length = 200)
  private String profileName;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "customer_id")
  private Customer customer;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "lead_id")
  private Lead lead;

  @Column(name = "hold_reason", length = 16)
  private String holdReason;

  @Column(name = "matched_by")
  private Long matchedBy;

  @Column(name = "intake_state", length = 8)
  private String intakeState;

  @Column(name = "reviewed_by")
  private Long reviewedBy;

  @Column(name = "reviewed_at")
  private Instant reviewedAt;

  @Column(name = "meta_blocked_at")
  private Instant metaBlockedAt;

  @Column(name = "meta_refused_at")
  private Instant metaRefusedAt;

  @Column(name = "last_inbound_at")
  private Instant lastInboundAt;

  @Column(name = "last_message_at", nullable = false)
  private Instant lastMessageAt;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Version
  @Column(nullable = false)
  private long version;

  protected WhatsAppConversation() {
    // for JPA
  }

  public WhatsAppConversation(String phoneNumberId, String phone, String waUserId, Instant now) {
    this.phoneNumberId = phoneNumberId;
    this.customerPhone = phone;
    this.waUserId = waUserId;
    this.lastMessageAt = now;
    this.createdAt = now;
  }

  /** The chat now belongs to this lead and its customer, and waits for nobody. */
  public void placeOn(Lead value) {
    this.holdReason = null;
    this.intakeState = null;
    this.lead = value;
    this.customer = value.getCustomer();
  }

  /** A person said whose chat it is; from then on its number does not have to say so. */
  public void matchedTo(Lead value, long userId) {
    placeOn(value);
    this.matchedBy = userId;
  }

  /** The number was taken off its customer before anyone answered from it. */
  public void forgetCustomer() {
    this.customer = null;
    this.lead = null;
  }

  public void hold(Hold reason) {
    if (customer != null || lead != null) {
      throw new IllegalStateException("A chat with a customer is never held");
    }
    this.holdReason = reason.name();
    // Several customers have the number, so it is no stranger's junk any more.
    if (intakeState == null || reason == Hold.AMBIGUOUS) {
      this.intakeState = Intake.NEW.name();
    }
  }

  /** Somebody no customer is known for wrote: a person looks at it. One in junk stays there. */
  public void waitForReview() {
    this.holdReason = null;
    if (intakeState == null) {
      this.intakeState = Intake.NEW.name();
    }
  }

  /** Its waiting messages were erased. That the number is somebody else's now stays known. */
  public void leaveIntake() {
    this.intakeState = null;
    if (getHold() != Hold.NUMBER_REUSED) {
      this.holdReason = null;
    }
  }

  /** A person put it there. What Meta knows of an earlier block no longer counts. */
  public void reviewed(Intake to, long userId, Instant at) {
    this.intakeState = to.name();
    this.reviewedBy = userId;
    this.reviewedAt = at;
    this.metaBlockedAt = null;
    this.metaRefusedAt = null;
  }

  public boolean isBlocked() {
    return Intake.BLOCKED.name().equals(intakeState);
  }

  /** WhatsApp gave the number to someone else; this chat keeps its customer and its history. */
  public void releasePhone() {
    this.formerPhone = customerPhone;
    this.customerPhone = null;
  }

  public void knownAs(String phone, String userId, String name) {
    if (customerPhone == null && phone != null) {
      customerPhone = phone;
    }
    if (waUserId == null && userId != null) {
      waUserId = userId;
    }
    if (name != null) {
      profileName = name;
    }
  }

  public void received(Instant at) {
    if (lastInboundAt == null || at.isAfter(lastInboundAt)) {
      lastInboundAt = at;
    }
    touched(at);
  }

  public void touched(Instant at) {
    if (at.isAfter(lastMessageAt)) {
      lastMessageAt = at;
    }
  }

  /**
   * No customer was known for it: staff wrote on the phone (ADR-165) and no answer came, or it is
   * in intake. A lead made with its number may have it, unless the person is blocked.
   */
  public boolean isNobodys() {
    return customer == null && lead == null && holdReason == null && !isBlocked();
  }

  /** Until when free text may be sent; null when only a template may. */
  public Instant textUntil(Instant now) {
    if (lastInboundAt == null) {
      return null;
    }
    Instant until = lastInboundAt.plus(WINDOW);
    return until.isAfter(now) ? until : null;
  }

  public Long getId() {
    return id;
  }

  public UUID getPublicId() {
    return publicId;
  }

  public String getCustomerPhone() {
    return customerPhone;
  }

  public String getWaUserId() {
    return waUserId;
  }

  public String getProfileName() {
    return profileName;
  }

  public Customer getCustomer() {
    return customer;
  }

  public Lead getLead() {
    return lead;
  }

  public Hold getHold() {
    return holdReason == null ? null : Hold.valueOf(holdReason);
  }

  public Intake getIntake() {
    return intakeState == null ? null : Intake.valueOf(intakeState);
  }

  public Instant getMetaBlockedAt() {
    return metaBlockedAt;
  }

  public Long getMatchedBy() {
    return matchedBy;
  }

  public Instant getLastInboundAt() {
    return lastInboundAt;
  }

  public Instant getLastMessageAt() {
    return lastMessageAt;
  }

  public Long getDealershipId() {
    return dealershipId;
  }
}
