package com.cargem.crm.api;

import java.time.Instant;

/**
 * How another module hands CRM an enquiry (MD-14, EP-MAIL). The email ingestion of the integration
 * module calls this; CRM applies the same capture rules as staff and partner-API capture, in the
 * caller's transaction and dealership.
 */
public interface LeadCapturePort {

  /** What an email said, already parsed. Any field may be null; at least one identifies it. */
  record EmailEnquiry(
      String firstName,
      String lastName,
      String email,
      String phone,
      String vehicleRegistration,
      String sourceCode,
      String subject,
      String message,
      long ingestionId,
      Instant receivedAt,
      boolean holdKnownCustomer,
      String postcode) {}

  /** The lead the enquiry landed on, and how. */
  record Captured(
      Long leadId,
      String leadPublicId,
      String outcome,
      String customerMatch,
      String leadSourceCode) {}

  /**
   * Creates a lead, or puts the enquiry on the customer's open lead (ADR-135). With {@code
   * holdKnownCustomer} (automatic intake) an enquiry whose email or phone belongs to more than one
   * customer is {@code HELD}: no lead, {@code leadId} and {@code leadPublicId} null.
   */
  Captured captureEmail(EmailEnquiry enquiry);

  /**
   * ADR-136: a paid reservation an email reported, in pounds (two places); {@code reservedAt} is
   * when the email says it was made.
   */
  record Reservation(java.math.BigDecimal amount, Instant reservedAt) {}

  /**
   * ADR-136: records the reservation an email reported on the lead the email landed on, once per
   * email, and moves the lead forward to Reserved / Deposit when it is open and in an earlier
   * stage. Never moves a lead backwards, never a won or lost one, and reserves no stock vehicle.
   * False when this email's reservation was already recorded.
   */
  boolean recordReservation(
      long leadId, String vehicleRegistration, Reservation reservation, long ingestionId);

  /**
   * ADR-136 backfill (approved by the user 2026-12-21 14:07): as {@link #recordReservation}, for an
   * email received before reservation emails were read. A lead a person moved after the email
   * arrived ({@code receivedAt}) keeps the stage they chose; the reservation is still recorded.
   */
  boolean recordEarlierReservation(
      long leadId,
      String vehicleRegistration,
      Reservation reservation,
      long ingestionId,
      Instant receivedAt);

  /**
   * INT-R-50 clean-up (approved by the user 2026-12-28 11:13): replaces the text of the emails on
   * this lead whose text is exactly {@code from}. A message a person wrote, or any other text, is
   * never touched. Returns how many were replaced.
   */
  int replaceEmailText(long leadId, String from, String to);

  /**
   * What a provider record said, normalised by a lead API gateway adapter (ADR-132). Any contact
   * field may be null; at least one identifies it. {@code siteId} null means the dealership's
   * default site for new records.
   */
  record ApiEnquiry(
      String firstName,
      String lastName,
      String email,
      String phone,
      String vehicleRegistration,
      String postcode,
      String sourceCode,
      String subject,
      String message,
      long ingestionId,
      Instant receivedAt,
      boolean sandbox,
      Long siteId) {}

  /**
   * Creates a lead from a provider record, or attaches it to the open lead it repeats, through the
   * same capture rules as the partner API (ADR-132 D1): never held, channel API.
   */
  Captured captureApi(ApiEnquiry enquiry);

  /**
   * Notes a later change to a provider record on its lead (ADR-132 D2): a comment on the lead's
   * conversation, never a stage, owner or status change.
   */
  void noteProviderUpdate(long leadId, String note);

  /** A customer an email's address or phone already belongs to (ADR-111). */
  record KnownCustomer(String publicId, String name) {}

  /** The customers holding this email or phone, main or extra contact; at most a few. */
  java.util.List<KnownCustomer> customersMatching(String email, String phone);
}
