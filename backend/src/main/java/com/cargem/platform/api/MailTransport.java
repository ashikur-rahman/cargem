package com.cargem.platform.api;

/**
 * A mail service that sends as a person's own mailbox (ADR-129), used by {@link EmailPort#sendAs}
 * in place of SMTP when it is switched on. Implemented outside {@code platform}, so this module
 * still depends on nothing internal.
 */
public interface MailTransport {

  /** Configured and switched on. */
  boolean enabled();

  /** Whether mail can go out as this address (a mailbox of the dealership's own domain). */
  boolean sendsAs(String address);

  /** The shared mailbox used when the sender's own address cannot be used. */
  String fallbackSender();

  /**
   * Sends one email as {@code from}, with replies to {@code replyTo}. Throws {@link
   * IllegalStateException} with a reason staff can act on when the service refuses it.
   */
  void send(
      String from, String replyTo, String to, String subject, String textBody, String htmlBody);
}
