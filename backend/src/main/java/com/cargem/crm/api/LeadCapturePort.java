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
      Instant receivedAt) {}

  /** The lead the enquiry landed on, and how. */
  record Captured(
      long leadId,
      String leadPublicId,
      String outcome,
      String customerMatch,
      String leadSourceCode) {}

  /** Creates a lead, or attaches the enquiry to the open lead it repeats. */
  Captured captureEmail(EmailEnquiry enquiry);
}
