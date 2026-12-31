package com.cargem.crm.api;

import java.util.Optional;

/**
 * What the documents module needs from CRM to issue customer documents from a lead and record what
 * happened on it (M-CUSTOMER-DOCUMENTS §3, §8): the lead and its customer as the signed-in member
 * may see them, the lead's conversation for an email that carries a document link, and a timeline
 * note when the customer acts through a link. The lead is the transaction until deals exist
 * (HOOK-R-1).
 */
public interface LeadDocumentsPort {

  /** A lead and its customer. {@code customerId} is null while the lead has no customer. */
  record LeadContext(
      long leadId,
      String leadPublicId,
      long dealershipId,
      Long customerId,
      String customerPublicId,
      String customerFirstName,
      String customerFullName,
      String customerEmail,
      String customerMobile,
      boolean doNotContact,
      Long assignedUserId,
      Long siteId,
      String vehicleRegistration,
      String vehicleDescription) {}

  /** A customer of the signed-in member's dealership. */
  record CustomerRef(long customerId, String customerPublicId, String fullName) {}

  /**
   * The lead, if the signed-in member may see it (a salesperson only their own); otherwise {@code
   * NOT_FOUND}, so existence is not disclosed.
   */
  LeadContext requireVisibleLead(String leadPublicId);

  /** A live customer of the signed-in member's dealership. */
  Optional<CustomerRef> customer(String customerPublicId);

  /**
   * Records an outbound email on the lead's conversation as queued, and sends it from the member's
   * own address once the caller's transaction commits (ADR-085); the conversation then shows {@code
   * SENT} or {@code FAILED}. {@code recordedText} is what the lead keeps and staff see: it may
   * differ from the text sent, because a customer link is a credential and is never stored
   * (LINK-R-2). Returns the message id.
   */
  long queueEmail(
      String leadPublicId,
      String fromAddress,
      String fromName,
      String to,
      String subject,
      String textBody,
      String htmlBody,
      String recordedText);

  /**
   * Whether a queued email went: {@code QUEUED}, {@code SENT} or {@code FAILED} with the reason.
   */
  record EmailOutcome(String status, String failure) {}

  /**
   * The outcome of emails {@link #queueEmail} queued, by message id, in the member's dealership.
   */
  java.util.Map<Long, EmailOutcome> emailOutcomes(java.util.Collection<Long> messageIds);

  /**
   * Adds a note to the lead's conversation without a member of staff, for something the customer
   * did through a link (IDD-R-12). Works without a signed-in principal: the dealership is explicit.
   */
  void customerActivityNote(long dealershipId, long leadId, String body);

  /**
   * As {@link #customerActivityNote}, for something the customer sent back: a document signed or
   * acknowledged, a file uploaded. A lead hidden from the board is back on it, and its salesperson
   * is told (ADR-163). Opening a document is not an answer.
   */
  void customerAnswered(long dealershipId, long leadId, String body);

  /**
   * Whether the signed-in member may see this customer as a salesperson does: a member who sees
   * every lead may; anyone else only when one of the customer's leads is assigned to them
   * (OD-CDOC-4).
   */
  boolean customerOnVisibleLead(long customerId);

  /** A lead the signed-in member may see, for the board's document markers. */
  record VisibleLead(String publicId, long leadId, Long customerId) {}

  /**
   * Of these leads, the ones the signed-in member may see (a salesperson only their own), in their
   * dealership; any other id is left out without saying why.
   */
  java.util.List<VisibleLead> visibleLeads(java.util.Collection<String> leadPublicIds);
}
