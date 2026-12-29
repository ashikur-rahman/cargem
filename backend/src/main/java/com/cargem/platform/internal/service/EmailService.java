package com.cargem.platform.internal.service;

import com.cargem.platform.api.EmailPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Sends transactional email when an SMTP transport is configured, and logs instead when it is not.
 *
 * <p>Logging the link rather than failing is a deliberate development affordance and is safe
 * because the link is single-use and short-lived. In production {@code SMTP_HOST} is set, so the
 * mail path is used and the token never appears in logs.
 */
@Service
public class EmailService implements EmailPort {

  private static final Logger log = LoggerFactory.getLogger(EmailService.class);

  private final ObjectProvider<JavaMailSender> mailSender;
  private final ObjectProvider<com.cargem.platform.api.MailTransport> transport;
  private final String fromAddress;

  public EmailService(
      ObjectProvider<JavaMailSender> mailSender,
      ObjectProvider<com.cargem.platform.api.MailTransport> transport,
      @org.springframework.beans.factory.annotation.Value(
              "${cargem.email.from:no-reply@cargem.local}")
          String fromAddress) {
    this.mailSender = mailSender;
    this.transport = transport;
    this.fromAddress = fromAddress;
  }

  @Override
  public void sendPasswordReset(String toEmail, String displayName, String resetUrl) {
    send(
        toEmail,
        "Reset your Cargem password",
        """
        Hello %s,

        Someone asked to reset the password for your Cargem Inventory account.
        If this was you, open the link below. It expires in 60 minutes and can be used once.

        %s

        If you did not request this, you can ignore this email; your password has not changed.
        """
            .formatted(displayName, resetUrl));
  }

  @Override
  public void sendInvitation(String toEmail, String displayName, String inviteUrl) {
    send(
        toEmail,
        "You have been invited to Cargem Inventory",
        """
        Hello %s,

        An account has been created for you on Cargem Inventory.
        Open the link below to choose your password. It expires in 7 days and can be used once.

        %s
        """
            .formatted(displayName, inviteUrl));
  }

  @Override
  public boolean isConfigured() {
    com.cargem.platform.api.MailTransport t = transport.getIfAvailable();
    return (t != null && t.enabled()) || mailSender.getIfAvailable() != null;
  }

  @Override
  public void sendNotice(String to, String subject, String textBody) {
    com.cargem.platform.api.MailTransport t = transport.getIfAvailable();
    if (t != null && t.enabled()) {
      t.send(t.fallbackSender(), t.fallbackSender(), to, subject, textBody, null);
      return;
    }
    sendAs(fromAddress, "Cargem", to, subject, textBody, null);
  }

  @Override
  public void sendAs(
      String fromAddress,
      String fromName,
      String to,
      String subject,
      String textBody,
      String htmlBody) {
    com.cargem.platform.api.MailTransport t = transport.getIfAvailable();
    if (t != null && t.enabled()) {
      // ADR-129: as the person's own mailbox; otherwise as the shared one, with replies to them.
      String as = t.sendsAs(fromAddress) ? fromAddress : t.fallbackSender();
      t.send(as, fromAddress, to, subject, textBody, htmlBody);
      return;
    }
    JavaMailSender sender = mailSender.getIfAvailable();
    if (sender == null) {
      throw new IllegalStateException("Email is not set up on this server");
    }
    jakarta.mail.internet.MimeMessage message = sender.createMimeMessage();
    try {
      var helper =
          new org.springframework.mail.javamail.MimeMessageHelper(
              message, htmlBody != null, java.nio.charset.StandardCharsets.UTF_8.name());
      helper.setFrom(fromAddress, fromName);
      helper.setReplyTo(fromAddress);
      helper.setTo(to);
      helper.setSubject(subject);
      if (htmlBody != null) {
        helper.setText(textBody, htmlBody);
      } else {
        helper.setText(textBody, false);
      }
    } catch (jakarta.mail.MessagingException | java.io.UnsupportedEncodingException ex) {
      throw new IllegalArgumentException("The email could not be composed", ex);
    }
    sender.send(message);
  }

  private void send(String to, String subject, String body) {
    JavaMailSender sender = mailSender.getIfAvailable();
    if (sender == null) {
      // No transport configured (OD-009): surface the link in the log so a developer can proceed.
      log.warn(
          "SMTP is not configured; email to {} with subject '{}' was not sent. Body follows.\n{}",
          to,
          subject,
          body);
      return;
    }
    SimpleMailMessage message = new SimpleMailMessage();
    message.setFrom(fromAddress);
    message.setTo(to);
    message.setSubject(subject);
    message.setText(body);
    try {
      sender.send(message);
    } catch (RuntimeException ex) {
      // A mail failure must not fail the business operation that triggered it: the token exists and
      // the user can request another. Log loudly so the operator can see delivery is broken.
      log.error("Failed to send '{}' email to {}", subject, to, ex);
    }
  }
}
