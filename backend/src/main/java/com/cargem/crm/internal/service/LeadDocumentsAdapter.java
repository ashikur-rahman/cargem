package com.cargem.crm.internal.service;

import com.cargem.crm.api.LeadDocumentsPort;
import com.cargem.crm.internal.domain.Customer;
import com.cargem.crm.internal.domain.Lead;
import com.cargem.crm.internal.domain.LeadMessage;
import com.cargem.crm.internal.repo.CustomerRepository;
import com.cargem.crm.internal.repo.LeadMessageRepository;
import com.cargem.identity.api.IdentityPort;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * CRM's side of {@link LeadDocumentsPort}: the same visibility and sending rules as the lead page.
 */
@Service
public class LeadDocumentsAdapter implements LeadDocumentsPort {

  private final LeadService leads;
  private final CustomerRepository customers;
  private final LeadMessageRepository messages;
  private final ApplicationEventPublisher events;
  private final JdbcTemplate jdbc;
  private final IdentityPort identity;
  private final Clock clock;

  public LeadDocumentsAdapter(
      LeadService leads,
      CustomerRepository customers,
      LeadMessageRepository messages,
      ApplicationEventPublisher events,
      JdbcTemplate jdbc,
      IdentityPort identity,
      Clock clock) {
    this.leads = leads;
    this.customers = customers;
    this.messages = messages;
    this.events = events;
    this.jdbc = jdbc;
    this.identity = identity;
    this.clock = clock;
  }

  @Override
  @Transactional(readOnly = true, propagation = Propagation.SUPPORTS)
  public LeadContext requireVisibleLead(String leadPublicId) {
    Lead lead = leads.requireVisibleLead(leadPublicId);
    Customer c = lead.getCustomer();
    String mobile =
        c == null
            ? null
            : (c.getMobile() != null && !c.getMobile().isBlank() ? c.getMobile() : c.getPhone());
    return new LeadContext(
        lead.getId(),
        lead.getPublicId().toString(),
        lead.getDealershipId(),
        c == null ? null : c.getId(),
        c == null ? null : c.getPublicId().toString(),
        c == null ? null : c.getFirstName(),
        c == null ? lead.displayName() : c.displayName(),
        c == null ? null : c.getEmail(),
        mobile,
        lead.isDoNotContact(),
        lead.getAssignedUserId(),
        lead.getSiteId(),
        lead.getVehicleVrm());
  }

  @Override
  @Transactional(readOnly = true, propagation = Propagation.SUPPORTS)
  public Optional<CustomerRef> customer(String customerPublicId) {
    UUID id;
    try {
      id = UUID.fromString(customerPublicId);
    } catch (IllegalArgumentException ex) {
      return Optional.empty();
    }
    return customers
        .findByPublicIdAndDeletedAtIsNull(id)
        .map(c -> new CustomerRef(c.getId(), c.getPublicId().toString(), c.displayName()));
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public long queueEmail(
      String leadPublicId,
      String fromAddress,
      String fromName,
      String to,
      String subject,
      String textBody,
      String htmlBody,
      String recordedText) {
    Lead lead = leads.requireVisibleLead(leadPublicId);
    if (lead.isDoNotContact()) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "This customer asked not to be contacted");
    }
    long actor =
        identity
            .currentUser()
            .map(IdentityPort.CurrentUser::id)
            .orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED));
    LeadMessage saved =
        messages.save(
            LeadMessage.outbound(
                lead, "EMAIL", subject, recordedText, actor, "QUEUED", clock.instant()));
    events.publishEvent(
        new LeadEmailSender.Prepared(
            saved.getId(), fromAddress, fromName, to, subject, textBody, htmlBody));
    return saved.getId();
  }

  @Override
  @Transactional(readOnly = true, propagation = Propagation.SUPPORTS)
  public java.util.Map<Long, EmailOutcome> emailOutcomes(java.util.Collection<Long> messageIds) {
    java.util.Map<Long, EmailOutcome> out = new java.util.HashMap<>();
    if (messageIds.isEmpty()) {
      return out;
    }
    messages
        .findAllById(messageIds)
        .forEach(
            m -> out.put(m.getId(), new EmailOutcome(m.getSendStatus(), m.getFailureReason())));
    return out;
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void customerActivityNote(long dealershipId, long leadId, String body) {
    jdbc.update(
        "INSERT INTO lead_messages (dealership_id, lead_id, channel, direction, body, occurred_at,"
            + " send_status) VALUES (?, ?, 'NOTE', 'INBOUND', ?, ?, 'LOGGED')",
        dealershipId,
        leadId,
        body,
        java.sql.Timestamp.from(clock.instant()));
  }
}
