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
}
