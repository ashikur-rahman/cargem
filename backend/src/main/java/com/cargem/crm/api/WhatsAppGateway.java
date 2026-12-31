package com.cargem.crm.api;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Meta's WhatsApp Cloud API as CRM needs it (ADR-161), implemented by the integration module. Every
 * method acts for the caller's dealership; none of them throws for a refusal by Meta.
 */
public interface WhatsAppGateway {

  /** To whom: the number when known, otherwise Meta's id of the person. */
  record Recipient(String phone, String userId) {}

  /** A value for a template's placeholder; {@code name} is its number or its name. */
  record Value(String name, String text) {}

  enum Outcome {
    ACCEPTED,
    REFUSED,
    /** The connection broke after sending: nobody knows. Never sent again by itself. */
    UNCONFIRMED
  }

  record Sent(Outcome outcome, String messageId, Integer errorCode, String reason) {}

  /** An approved template Cargem can fill in: text only. */
  record Template(
      String name,
      String language,
      String category,
      String header,
      String body,
      String footer,
      List<String> placeholders,
      boolean named) {}

  /** Meta's id of the business number, or null when WhatsApp is not set up for this dealership. */
  String phoneNumberId();

  /** True when sending is set up and switched on. */
  boolean sending();

  /** Since when Meta refuses the access token; null once something works again. */
  Instant accessRefusedAt();

  /**
   * Since when our number is cut off from Cargem, as far as Meta was asked; null while it works.
   */
  Instant disconnectedAt();

  /** False when this server writes only to a list of test phones and this is not one of them. */
  boolean mayWriteTo(Recipient to);

  Sent sendText(Recipient to, String text, String clientRef);

  Sent sendTemplate(Recipient to, Template template, List<Value> values, String clientRef);

  enum Fetch {
    FETCHED,
    /** Larger than Cargem keeps. */
    TOO_LARGE,
    /** Worth another try later. */
    NOT_NOW
  }

  record Fetched(Fetch outcome, byte[] content) {}

  /** True when Cargem has an access token for Meta, whether or not sending is switched on. */
  boolean canFetch();

  /** A file a customer sent, by Meta's id of it. */
  Fetched fetch(String mediaId);

  /** Tells the customer their messages up to this one were read; a failure is ignored. */
  void markRead(String messageId);

  /** What became of asking Meta to block or unblock somebody. */
  enum Block {
    DONE,
    /** Not decided, such as while Meta has a fault: the same question may be asked again. */
    NOT_NOW,
    /** Meta's answer, which asking again does not change. */
    REFUSED,
    /** This server does not ask Meta. */
    OFF
  }

  /** {@code reason}: why it is not done, in our words; null when it is. */
  record Blocking(Block outcome, String reason) {}

  /**
   * Meta blocks the person, or no longer: a blocked one can neither write to us nor be written to.
   * Meta blocks only somebody who wrote in the last 24 hours.
   */
  Blocking block(Recipient person, boolean blocked);

  /** The approved templates, at most a few minutes old; empty when Meta did not give them. */
  Optional<List<Template>> templates();
}
