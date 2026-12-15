package com.cargem.crm.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.crm.api.CrmDtos;
import com.cargem.crm.internal.domain.Customer;
import com.cargem.crm.internal.domain.Lead;
import com.cargem.crm.internal.domain.LeadMessage;
import com.cargem.crm.internal.repo.LeadMessageRepository;
import com.cargem.identity.api.IdentityPort;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A lead's conversation (EP-LBC-009, EP-LBC-010): comments, emails sent from the salesperson's own
 * address (ADR-085), and SMS or WhatsApp messages, which are recorded but not sent until a provider
 * is chosen. Every entry goes to {@code lead_messages}, the one conversation store (M-CRM §7).
 *
 * <p>An email is stored {@code QUEUED} in the caller's transaction and sent only after it commits
 * ({@link LeadEmailSender}), so a rolled-back request never sends mail (AGENTS §5.6).
 */
@Service
public class LeadConversationService {

  static final Set<String> CHANNELS = Set.of("NOTE", "EMAIL", "SMS", "WHATSAPP");

  private final LeadService leads;
  private final LeadMessageRepository messages;
  private final IdentityPort identity;
  private final AuditPort audit;
  private final ApplicationEventPublisher events;
  private final Clock clock;

  public LeadConversationService(
      LeadService leads,
      LeadMessageRepository messages,
      IdentityPort identity,
      AuditPort audit,
      ApplicationEventPublisher events,
      Clock clock) {
    this.leads = leads;
    this.messages = messages;
    this.identity = identity;
    this.audit = audit;
    this.events = events;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public List<CrmDtos.MessageItem> conversation(String publicId) {
    Lead lead = leads.requireVisibleLead(publicId);
    List<LeadMessage> rows = messages.findByLeadIdOrderByOccurredAtAscIdAsc(lead.getId());
    Map<Long, String> names =
        leads.displayNames(rows.stream().map(LeadMessage::getActorUserId).toList());
    return rows.stream().map(m -> item(m, names)).toList();
  }

  @Transactional
  public CrmDtos.MessageItem add(String publicId, CrmDtos.NewMessageRequest request) {
    Lead lead = leads.requireVisibleLead(publicId);
    String channel = request.channel().trim().toUpperCase(Locale.ROOT);
    if (!CHANNELS.contains(channel)) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "Unknown channel");
    }
    IdentityPort.CurrentUser actor =
        identity.currentUser().orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED));
    Instant now = clock.instant();
    Customer customer = lead.getCustomer();
    String subject = request.subject() == null ? null : request.subject().trim();

    LeadMessage message;
    String to = null;
    String from = null;
    switch (channel) {
      case "NOTE" ->
          message =
              LeadMessage.outbound(lead, "NOTE", null, request.body(), actor.id(), "LOGGED", now);
      case "EMAIL" -> {
        requireContactAllowed(lead);
        from =
            identity
                .emailOf(actor.id(), actor.dealershipId())
                .orElseThrow(
                    () ->
                        new DomainException(
                            ErrorCode.VALIDATION_FAILED,
                            "Add your email address in My profile before sending email"));
        to = customer == null ? null : customer.getEmail();
        if (to == null || to.isBlank()) {
          throw new DomainException(
              ErrorCode.VALIDATION_FAILED, "This lead has no customer email address");
        }
        if (subject == null || subject.isEmpty()) {
          throw new DomainException(ErrorCode.VALIDATION_FAILED, "An email needs a subject");
        }
        message =
            LeadMessage.outbound(lead, "EMAIL", subject, request.body(), actor.id(), "QUEUED", now);
      }
      default -> {
        // SMS and WHATSAPP: no provider is chosen (OD), so the message is recorded, not sent.
        requireContactAllowed(lead);
        String phone =
            customer == null
                ? null
                : (customer.getMobile() != null && !customer.getMobile().isBlank()
                    ? customer.getMobile()
                    : customer.getPhone());
        if (phone == null || phone.isBlank()) {
          throw new DomainException(
              ErrorCode.VALIDATION_FAILED, "This lead has no customer phone number");
        }
        message =
            LeadMessage.outbound(lead, channel, null, request.body(), actor.id(), "LOGGED", now);
      }
    }
    LeadMessage saved = messages.save(message);
    audit.record(
        AuditAction.LEAD_MESSAGE_SENT,
        "LEAD",
        lead.getId(),
        null,
        channel,
        Map.of("channel", channel, "status", saved.getSendStatus()));
    if ("EMAIL".equals(channel)) {
      String fromName = (actor.firstName() + " " + actor.lastName()).trim();
      events.publishEvent(
          new LeadEmailSender.Queued(saved.getId(), from, fromName, to, subject, request.body()));
    }
    return item(saved, leads.displayNames(List.of(actor.id())));
  }

  private static void requireContactAllowed(Lead lead) {
    if (lead.isDoNotContact()) {
      // CRM-R-110: the screen hides the send actions; the server refuses them as well.
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "This lead is marked do not contact");
    }
  }

  private static CrmDtos.MessageItem item(LeadMessage m, Map<Long, String> names) {
    return new CrmDtos.MessageItem(
        m.getId(),
        m.getChannel(),
        m.getDirection(),
        m.getSubject(),
        m.getBody(),
        m.getSendStatus(),
        m.getFailureReason(),
        m.getOccurredAt(),
        m.getActorUserId() == null ? null : names.get(m.getActorUserId()));
  }
}
