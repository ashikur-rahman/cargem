package com.cargem.crm.internal.service;

import com.cargem.crm.internal.repo.LeadMessageRepository;
import com.cargem.platform.api.EmailPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends a queued lead email once the request that wrote it has committed (AGENTS §5.6), then
 * records the outcome on the message: {@code SENT}, or {@code FAILED} with a reason staff can read.
 * Neither the address nor the text is logged.
 */
@Component
public class LeadEmailSender {

  private static final Logger log = LoggerFactory.getLogger(LeadEmailSender.class);

  /**
   * Published by {@link LeadConversationService} for each email it stores as QUEUED; {@code body}
   * is the {@link EmailMarkup} the salesperson wrote.
   */
  public record Queued(
      long messageId, String from, String fromName, String to, String subject, String body) {}

  /**
   * An email whose two parts were already rendered by the caller (customer documents, ADR-121): the
   * template engine escapes every value, so the HTML is safe as given.
   */
  public record Prepared(
      long messageId,
      String from,
      String fromName,
      String to,
      String subject,
      String text,
      String html) {}

  private final EmailPort email;
  private final LeadMessageRepository messages;

  public LeadEmailSender(EmailPort email, LeadMessageRepository messages) {
    this.email = email;
    this.messages = messages;
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void send(Queued queued) {
    deliver(
        queued.messageId(),
        queued.from(),
        queued.fromName(),
        queued.to(),
        queued.subject(),
        EmailMarkup.toPlain(queued.body()),
        EmailMarkup.toHtml(queued.body()));
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void send(Prepared prepared) {
    deliver(
        prepared.messageId(),
        prepared.from(),
        prepared.fromName(),
        prepared.to(),
        prepared.subject(),
        prepared.text(),
        prepared.html());
  }

  private void deliver(
      long messageId,
      String from,
      String fromName,
      String to,
      String subject,
      String text,
      String html) {
    String failure = null;
    try {
      email.sendAs(from, fromName, to, subject, text, html);
    } catch (IllegalStateException ex) {
      failure = ex.getMessage();
    } catch (RuntimeException ex) {
      log.warn("Lead email {} was not delivered: {}", messageId, ex.getClass().getName());
      failure = "The mail server did not accept the email";
    }
    String reason = failure;
    messages
        .findById(messageId)
        .ifPresent(
            m -> {
              if (reason == null) {
                m.sent();
              } else {
                m.failed(reason);
              }
              messages.save(m);
            });
  }
}
