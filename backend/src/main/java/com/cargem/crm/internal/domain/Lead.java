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
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.TenantId;

/**
 * An enquiry. It points at a customer rather than copying contact details, and it holds a stage
 * plus an explicit terminal outcome.
 *
 * <p>{@code lostAt} / {@code lostReason} are separate from the stage so "which stage did we lose
 * them from" is answerable (ADR-082). A won or lost lead is terminal but is never deleted.
 */
@Entity
@Table(name = "leads")
public class Lead {

  /** The dealership this row belongs to. Hibernate writes and filters it (ADR-096). */
  @TenantId
  @Column(name = "dealership_id", nullable = false, updatable = false)
  private Long dealershipId;

  /**
   * The site the lead belongs to: the creating user's primary site, otherwise the dealership's
   * default site (design §3 rule 3). Required since V22. Site access never limits who sees a lead
   * (TQ-3b).
   */
  @Column(name = "site_id", nullable = false)
  private Long siteId;

  public enum Temperature {
    COLD,
    WARM,
    HOT
  }

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "public_id", nullable = false, updatable = false)
  private UUID publicId = UUID.randomUUID();

  /**
   * Null when the enquiry carried no phone or email ({@code NONE}) or matched more than one
   * customer ({@code AMBIGUOUS}): MD-14, LEAD-R-26. The lead then stands on its intake name and
   * registration.
   */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "customer_id")
  private Customer customer;

  /** How the customer was resolved at capture (V22_5). Null for leads created before V22_5. */
  public enum CustomerMatch {
    CREATED,
    MATCHED,
    NONE,
    AMBIGUOUS
  }

  @Column(name = "customer_match", length = 10, updatable = false)
  private String customerMatch;

  /** The names as the enquiry gave them; never updated (LEAD-R-30). */
  @Column(name = "intake_first_name", length = 80, updatable = false)
  private String intakeFirstName;

  @Column(name = "intake_last_name", length = 80, updatable = false)
  private String intakeLastName;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "source_id", nullable = false)
  private LeadSource source;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "stage_id", nullable = false)
  private PipelineStage stage;

  @Column(name = "assigned_user_id")
  private Long assignedUserId;

  @Column(name = "temperature", nullable = false, length = 8)
  private String temperature = Temperature.WARM.name();

  /**
   * ADR-149: when a person marked {@link #temperature} by hand; null while the system works it out.
   */
  @Column(name = "temperature_set_at")
  private Instant temperatureSetAt;

  @Column(name = "temperature_set_by")
  private Long temperatureSetBy;

  @Column(name = "temperature_reason", length = 500)
  private String temperatureReason;

  /** ADR-084: entering a stage resets the clock. Days in stage is derived from this. */
  @Column(name = "entered_stage_at", nullable = false)
  private Instant enteredStageAt = Instant.now();

  @Column(name = "do_not_contact", nullable = false)
  private boolean doNotContact;

  @Column(name = "won_at")
  private Instant wonAt;

  @Column(name = "lost_at")
  private Instant lostAt;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "lost_reason_id")
  private LostReason lostReason;

  @Column(name = "notes")
  private String notes;

  /** V22_9 (EP-LBC-008): set when a manager hides the lead from the board and list. */
  @Column(name = "board_hidden_at")
  private Instant boardHiddenAt;

  @Column(name = "board_hidden_by")
  private Long boardHiddenBy;

  /**
   * The VRM the enquiry named. The inventory module does not exist yet, so this is the matching key
   * for duplicate detection until lead_vehicles is wired; it is not a second inventory source.
   */
  @Column(name = "vehicle_vrm", length = 10)
  private String vehicleVrm;

  /**
   * The registration the enquiry named; never changes (ADR-134). {@code vehicleVrm} is the primary.
   */
  @Column(name = "intake_vehicle_vrm", length = 10, updatable = false)
  private String intakeVehicleVrm;

  /** Sandbox rows never appear on the board, in reports, routing or outbound delivery (ADR-092). */
  @Column(nullable = false)
  private boolean sandbox;

  @Version
  @Column(name = "version", nullable = false)
  private long version;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt = Instant.now();

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt = Instant.now();

  protected Lead() {
    // for JPA
  }

  public Lead(Customer customer, LeadSource source, PipelineStage stage, long siteId, Instant now) {
    this.customer = customer;
    this.siteId = siteId;
    this.source = source;
    this.stage = stage;
    this.enteredStageAt = now;
    this.createdAt = now;
    this.updatedAt = now;
  }

  /** Records what the enquiry said and how its customer was resolved. Called once, at capture. */
  public void recordIntake(
      String firstName, String lastName, CustomerMatch match, String vrm, Instant now) {
    if (this.customerMatch != null) {
      throw new IllegalStateException("Intake already recorded");
    }
    if (customer == null && match != CustomerMatch.NONE && match != CustomerMatch.AMBIGUOUS) {
      throw new IllegalStateException("A lead without a customer must be NONE or AMBIGUOUS");
    }
    this.intakeFirstName = firstName;
    this.intakeLastName = lastName;
    this.customerMatch = match.name();
    this.vehicleVrm = vrm;
    this.intakeVehicleVrm = vrm;
    this.updatedAt = now;
  }

  /**
   * EP-LBC-020: a lead captured without a customer (no phone or email in the enquiry) gets one
   * later. Only once: a lead's customer is never swapped here. The capture-time match is kept as
   * recorded (the column is not updatable); the screen reads "added later" from the customer.
   */
  public void attachCustomer(Customer value, Instant now) {
    if (this.customer != null) {
      throw new IllegalStateException("The lead already has a customer");
    }
    this.customer = value;
    this.updatedAt = now;
  }

  public String getCustomerMatch() {
    return customerMatch;
  }

  public String getIntakeFirstName() {
    return intakeFirstName;
  }

  public String getIntakeLastName() {
    return intakeLastName;
  }

  /** The customer's name when there is one, otherwise the name the enquiry gave. */
  public String displayName() {
    if (customer != null) {
      return customer.displayName();
    }
    String name =
        ((intakeFirstName == null ? "" : intakeFirstName)
                + " "
                + (intakeLastName == null ? "" : intakeLastName))
            .trim();
    return name.isEmpty() ? (vehicleVrm == null ? "Unknown" : vehicleVrm) : name;
  }

  /** True when the lead is still on the board. A won or lost lead is terminal. */
  public boolean isOpen() {
    return wonAt == null && lostAt == null;
  }

  public void moveTo(PipelineStage next, Instant now) {
    requireOpen();
    if (!next.isActive()) {
      throw new IllegalStateException("Stage is not active");
    }
    this.stage = next;
    this.enteredStageAt = now;
    this.updatedAt = now;
    if (next.isTerminal()) {
      this.wonAt = now;
    }
  }

  /** ADR-082: Lost is an outcome, not a stage. */
  public void markLost(LostReason reason, Instant now, String note) {
    requireOpen();
    this.lostAt = now;
    this.lostReason = reason;
    if (note != null && !note.isBlank()) {
      this.notes = note.trim();
    }
    this.updatedAt = now;
  }

  /** ADR-142: won or lost by mistake. The stage clock restarts only when the stage changes. */
  public void reopen(PipelineStage back, Instant now) {
    if (isOpen()) {
      throw new IllegalStateException("Lead is already open");
    }
    this.wonAt = null;
    this.lostAt = null;
    this.lostReason = null;
    if (!back.getId().equals(this.stage.getId())) {
      this.stage = back;
      this.enteredStageAt = now;
    }
    this.updatedAt = now;
  }

  public void assignTo(Long userId, Instant now) {
    this.assignedUserId = userId;
    this.updatedAt = now;
  }

  /** ADR-149: a person's own mark, or with no value back to what the system works out. */
  public void markTemperature(Temperature value, long by, String reason, Instant now) {
    this.temperature = (value == null ? Temperature.WARM : value).name();
    this.temperatureSetAt = value == null ? null : now;
    this.temperatureSetBy = value == null ? null : by;
    this.temperatureReason = value == null ? null : reason;
    this.updatedAt = now;
  }

  public void setDoNotContact(boolean value, Instant now) {
    this.doNotContact = value;
    this.updatedAt = now;
  }

  public void setVehicleVrm(String value, Instant now) {
    this.vehicleVrm = value;
    this.updatedAt = now;
  }

  /** Hide from, or show again on, the board and list. History and the lead itself are untouched. */
  public void setBoardHidden(boolean hidden, Long actorUserId, Instant now) {
    this.boardHiddenAt = hidden ? now : null;
    this.boardHiddenBy = hidden ? actorUserId : null;
    this.updatedAt = now;
  }

  public boolean isBoardHidden() {
    return boardHiddenAt != null;
  }

  public void setSandbox(boolean value) {
    this.sandbox = value;
  }

  public String getVehicleVrm() {
    return vehicleVrm;
  }

  public boolean isSandbox() {
    return sandbox;
  }

  private void requireOpen() {
    if (!isOpen()) {
      throw new IllegalStateException("Lead is already closed");
    }
  }

  public Long getId() {
    return id;
  }

  public UUID getPublicId() {
    return publicId;
  }

  public Customer getCustomer() {
    return customer;
  }

  public LeadSource getSource() {
    return source;
  }

  public String getIntakeVehicleVrm() {
    return intakeVehicleVrm;
  }

  /**
   * ADR-134: an open lead's primary registration; it must already be one of its registrations. The
   * source is not chosen: the one the lead came in on stays primary (ADR-135).
   */
  public void choosePrimaryRegistration(String vrm, Instant now) {
    requireOpenForChange();
    this.vehicleVrm = vrm;
    this.updatedAt = now;
  }

  private void requireOpenForChange() {
    if (!isOpen()) {
      throw new IllegalStateException("A closed lead keeps its primary registration");
    }
  }

  public PipelineStage getStage() {
    return stage;
  }

  public Long getAssignedUserId() {
    return assignedUserId;
  }

  public String getTemperature() {
    return temperature;
  }

  public Instant getEnteredStageAt() {
    return enteredStageAt;
  }

  public boolean isDoNotContact() {
    return doNotContact;
  }

  public Instant getWonAt() {
    return wonAt;
  }

  public Instant getLostAt() {
    return lostAt;
  }

  public LostReason getLostReason() {
    return lostReason;
  }

  public String getNotes() {
    return notes;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public Long getSiteId() {
    return siteId;
  }

  public Long getDealershipId() {
    return dealershipId;
  }
}
