package com.cargem.platform.api;

/**
 * Outbound transactional email.
 *
 * <p>An interface rather than direct JavaMail calls so that: the local profile can log instead of
 * sending; tests can assert what would have been sent; and OD-009 (no committed SMTP provider) is
 * honoured — the transport is configuration, not code.
 */
public interface EmailPort {

  void sendPasswordReset(String toEmail, String displayName, String resetUrl);

  void sendInvitation(String toEmail, String displayName, String inviteUrl);

  /** Distinguishes a real transport from the logging stub, for health and startup diagnostics. */
  boolean isConfigured();

  /**
   * Sends a plain notice from the system to a member of staff (ADR-150). Throws when it cannot
   * send, as {@link #sendAs} does; neither the address nor the text is logged.
   */
  void sendNotice(String to, String subject, String textBody);

  /**
   * Sends a message written by a member of staff, from their own address (ADR-085). Unlike the
   * system mails this throws when it cannot send, because the caller records the outcome: an {@link
   * IllegalStateException} when no transport is configured, any other runtime exception for a
   * delivery failure. The body is never logged. With {@code htmlBody} the message is sent as plain
   * text and HTML alternatives; the caller is responsible for the HTML being safe.
   */
  void sendAs(
      String fromAddress,
      String fromName,
      String to,
      String subject,
      String textBody,
      String htmlBody);
}
