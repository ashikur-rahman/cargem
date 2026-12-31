package com.cargem.crm.api;

import java.time.Instant;

/**
 * How the WhatsApp connection hands CRM what customers write and what became of our own messages
 * (ADR-161). Called for one dealership, each call its own transaction; every call may be repeated.
 */
public interface WhatsAppInbox {

  /** A photo, voice note, video or document in a message; Meta keeps it for 7 days. */
  record Attached(String mediaId, String mimeType, String name) {}

  /**
   * One message from or to a person. {@code phone} (digits, as Meta writes it) is null when the
   * person hides their number; {@code userId} is Meta's id of the person for this business. {@code
   * file} is null for a message without one.
   */
  record Incoming(
      String phoneNumberId,
      String phone,
      String userId,
      String profileName,
      String messageId,
      String type,
      String text,
      String replyTo,
      Instant sentAt,
      Attached file) {}

  /** Where a message went. */
  enum Placed {
    ON_LEAD,
    NEW_LEAD,
    /**
     * In WhatsApp Intake: no customer has the number, or it is not certain whose it is (ADR-170).
     */
    WAITING,
    /** Written on our phone to somebody who has no lead: it shows once they answer. */
    KEPT,
    /** Held before; or the customer deleted a message Cargem never had. */
    ALREADY_HELD
  }

  /** What Meta says about a message we sent. {@code clientRef} is the reference we sent with it. */
  record Progress(
      String messageId,
      String clientRef,
      String status,
      Integer errorCode,
      String reason,
      Instant at) {}

  Placed receive(Incoming message);

  /**
   * One message staff wrote in WhatsApp Business on the phone that shares our number (ADR-165); the
   * person in it is the customer. It opens no lead: a customer who wrote does.
   */
  Placed writtenOnPhone(Incoming message);

  /** False when Cargem did not send that message. */
  boolean progress(Progress progress);

  /** Fetches a few of the files that wait, and keeps them; returns how many were kept. */
  int fetchFiles();

  /** How many files are not fetched yet. */
  long filesWaiting();

  /**
   * Asks Meta to block whoever is blocked in Cargem only and wrote since Meta refused; returns how
   * many it blocked.
   */
  int blockWaiting();

  /** Marks messages that never got an answer from Meta as not confirmed; never sends again. */
  int expireUnanswered();
}
