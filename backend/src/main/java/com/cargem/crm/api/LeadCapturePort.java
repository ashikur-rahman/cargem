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
   * Creates a lead, or attaches the enquiry to the open lead it repeats. With {@code
   * holdKnownCustomer} (automatic intake, ADR-111) an existing customer's enquiry is {@code HELD}:
   * no lead, {@code leadId} and {@code leadPublicId} null.
   */
  Captured captureEmail(EmailEnquiry enquiry);

  /** A customer an email's address or phone already belongs to (ADR-111). */
  record KnownCustomer(String publicId, String name) {}

  /** The customers holding this email or phone, main or extra contact; at most a few. */
  java.util.List<KnownCustomer> customersMatching(String email, String phone);
}
