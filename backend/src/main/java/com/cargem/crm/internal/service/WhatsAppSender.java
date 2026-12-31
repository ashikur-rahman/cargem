package com.cargem.crm.internal.service;

import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppMessage;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppSend;
import com.cargem.crm.api.WhatsAppGateway;
import com.cargem.crm.api.WhatsAppGateway.Outcome;
import com.cargem.crm.api.WhatsAppGateway.Sent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Everything that waits for Meta (ADR-161), outside any transaction: when Meta is slow no database
 * connection is held, so the rest of Cargem does not slow down with it. A message is saved before
 * it is sent, and Meta's answer is recorded after.
 */
@Component
public class WhatsAppSender {

  private static final Logger log = LoggerFactory.getLogger(WhatsAppSender.class);

  private final WhatsAppChatService chats;
  private final WhatsAppGateway gateway;

  public WhatsAppSender(WhatsAppChatService chats, WhatsAppGateway gateway) {
    this.chats = chats;
    this.gateway = gateway;
  }

  /** EP-WA-005: the message as Meta left it. */
  public WhatsAppMessage send(String leadPublicId, WhatsAppSend request) {
    WhatsAppGateway.Template template = chats.template(request);
    WhatsAppChatService.Outgoing out = chats.queue(leadPublicId, request, template);
    if (out.to() == null) {
      return out.message();
    }
    long id = out.message().id();
    String ref = request.clientRef().toString();
    Sent sent;
    try {
      sent =
          template == null
              ? gateway.sendText(out.to(), out.message().text(), ref)
              : gateway.sendTemplate(out.to(), template, out.values(), ref);
    } catch (RuntimeException ex) {
      log.warn("WhatsApp message {} has no answer: {}", id, ex.getClass().getName());
      sent = new Sent(Outcome.UNCONFIRMED, null, null, null);
    }
    return chats.answered(id, sent);
  }

  /** EP-WA-006. */
  public void read(String leadPublicId) {
    for (String message : chats.markRead(leadPublicId)) {
      try {
        gateway.markRead(message);
      } catch (RuntimeException ex) {
        log.warn("WhatsApp was not told a message was read: {}", ex.getClass().getName());
      }
    }
  }
}
