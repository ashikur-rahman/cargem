package com.cargem.crm.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.crm.api.LeadCapturePort;
import com.cargem.crm.internal.domain.Lead;
import com.cargem.crm.internal.domain.LeadMessage;
import com.cargem.crm.internal.domain.LeadSource;
import com.cargem.crm.internal.domain.LeadSourceTouch;
import com.cargem.crm.internal.domain.LeadStageHistory;
import com.cargem.crm.internal.repo.LeadMessageRepository;
import com.cargem.crm.internal.repo.LeadSourceRepository;
import com.cargem.crm.internal.repo.LeadStageHistoryRepository;
import com.cargem.identity.api.IdentityPort;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Email capture (EP-MAIL, INT-R-24/39/40): the parsed enquiry goes through {@link
 * LeadCaptureService} with channel EMAIL, and the email's text is kept on the lead as an inbound
 * message, whether the lead is new or the enquiry was attached to an open one. A new lead is not
 * assigned: assignment is a separate, not-yet-built step (MD-06).
 */
@Service
public class EmailLeadCapture implements LeadCapturePort {

  private static final String FALLBACK_SOURCE = "EMAIL";

  private final LeadCaptureService capture;
  private final LeadSourceRepository sources;
  private final LeadMessageRepository messages;
  private final LeadStageHistoryRepository history;
  private final IdentityPort identity;
  private final AuditPort audit;
  private final Clock clock;
  private final com.cargem.crm.internal.repo.CustomerRepository customers;
  private final com.cargem.crm.internal.repo.LeadRepository leads;
  private final LeadReservationService reservations;
  private final LeadReturnService returns;

  public EmailLeadCapture(
      LeadCaptureService capture,
      LeadSourceRepository sources,
      LeadMessageRepository messages,
      LeadStageHistoryRepository history,
      IdentityPort identity,
      AuditPort audit,
      Clock clock,
      com.cargem.crm.internal.repo.CustomerRepository customers,
      com.cargem.crm.internal.repo.LeadRepository leads,
      LeadReservationService reservations,
      LeadReturnService returns) {
    this.returns = returns;
    this.reservations = reservations;
    this.customers = customers;
    this.leads = leads;
    this.capture = capture;
    this.sources = sources;
    this.messages = messages;
    this.history = history;
    this.identity = identity;
    this.audit = audit;
    this.clock = clock;
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public Captured captureEmail(EmailEnquiry in) {
    // A member uploading by hand, or the mailbox reader acting for its dealership (ADR-102).
    long dealership =
        identity
            .currentUser()
            .map(IdentityPort.CurrentUser::dealershipId)
            .orElseGet(
                () ->
                    com.cargem.platform.api.tenancy.CurrentDealership.get()
                        .orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED)));
    LeadSource source = resolveSource(in.sourceCode());
    Instant now = clock.instant();

    LeadCaptureService.Result result =
        capture.capture(
            new LeadCaptureService.Enquiry(
                in.firstName(),
                in.lastName(),
                safeEmail(in.email()),
                safePhone(in.phone()),
                safeVrm(in.vehicleRegistration()),
                source,
                dealership,
                identity.siteForNewRecords(dealership, null),
                false,
                now),
            in.holdKnownCustomer());
    if (result.outcome() == LeadCaptureService.Outcome.HELD) {
      return new Captured(null, null, "HELD", result.match().name(), source.getCode());
    }
    Lead lead = result.lead();
    boolean created = result.outcome() == LeadCaptureService.Outcome.CREATED;
    // The email's postcode fills in a customer this email created; a known customer's address is
    // never changed by an email.
    if (in.postcode() != null
        && result.match() == Lead.CustomerMatch.CREATED
        && lead.getCustomer() != null
        && lead.getCustomer().getPostcode() == null) {
      lead.getCustomer().setPostcode(in.postcode());
    }

    if (created) {
      history.save(
          new LeadStageHistory(lead.getId(), null, lead.getStage().getId(), now, null, "email")
              .in(null, lead.getSiteId()));
    }
    if (in.message() != null && !in.message().isBlank()) {
      String subject =
          in.subject() == null
              ? null
              : in.subject().substring(0, Math.min(200, in.subject().length()));
      messages.save(new LeadMessage(lead, "EMAIL", "INBOUND", subject, in.message(), now));
    }
    capture.touch(lead, source, LeadSourceTouch.Channel.EMAIL, null, in.ingestionId(), null, now);
    audit.record(
        AuditAction.LEAD_CREATED,
        "LEAD",
        lead.getId(),
        null,
        created ? "lead created from email" : "repeat email attached",
        null);

    return new Captured(
        lead.getId(),
        lead.getPublicId().toString(),
        result.outcome().name(),
        result.match().name(),
        source.getCode());
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public Captured captureApi(ApiEnquiry in) {
    long dealership = currentDealership();
    LeadSource source = resolveSource(in.sourceCode());
    Instant now = clock.instant();
    // The partner API's rules (ADR-132 D1): never held, so a known customer's deal is a lead.
    LeadCaptureService.Result result =
        capture.capture(
            new LeadCaptureService.Enquiry(
                in.firstName(),
                in.lastName(),
                safeEmail(in.email()),
                safePhone(in.phone()),
                safeVrm(in.vehicleRegistration()),
                source,
                dealership,
                in.siteId() != null ? in.siteId() : identity.siteForNewRecords(dealership, null),
                in.sandbox(),
                now));
    Lead lead = result.lead();
    boolean created = result.outcome() == LeadCaptureService.Outcome.CREATED;
    if (in.postcode() != null
        && result.match() == Lead.CustomerMatch.CREATED
        && lead.getCustomer() != null
        && lead.getCustomer().getPostcode() == null) {
      lead.getCustomer().setPostcode(in.postcode());
    }
    if (created) {
      history.save(
          new LeadStageHistory(lead.getId(), null, lead.getStage().getId(), now, null, "api")
              .in(null, lead.getSiteId()));
    }
    if (in.message() != null && !in.message().isBlank()) {
      String subject =
          in.subject() == null
              ? null
              : in.subject().substring(0, Math.min(200, in.subject().length()));
      messages.save(new LeadMessage(lead, "PORTAL", "INBOUND", subject, in.message(), now));
    }
    capture.touch(lead, source, LeadSourceTouch.Channel.API, null, in.ingestionId(), null, now);
    audit.record(
        AuditAction.LEAD_CREATED,
        "LEAD",
        lead.getId(),
        null,
        created ? "lead created from provider API" : "repeat provider record attached",
        null);
    return new Captured(
        lead.getId(),
        lead.getPublicId().toString(),
        result.outcome().name(),
        result.match().name(),
        source.getCode());
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public boolean recordReservation(
      long leadId, String vehicleRegistration, Reservation reservation, long ingestionId) {
    return reservation(leadId, vehicleRegistration, reservation, ingestionId, null);
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public boolean recordEarlierReservation(
      long leadId,
      String vehicleRegistration,
      Reservation reservation,
      long ingestionId,
      Instant receivedAt) {
    return reservation(leadId, vehicleRegistration, reservation, ingestionId, receivedAt);
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public int replaceEmailText(long leadId, String from, String to) {
    if (from == null || to == null || to.isBlank() || from.equals(to)) {
      return 0;
    }
    int replaced = 0;
    for (LeadMessage m : messages.findByLeadIdOrderByOccurredAtAscIdAsc(leadId)) {
      if ("EMAIL".equals(m.getChannel())
          && "INBOUND".equals(m.getDirection())
          && m.getActorUserId() == null
          && from.equals(m.getBody())) {
        m.replaceBody(to);
        replaced++;
      }
    }
    return replaced;
  }

  private boolean reservation(
      long leadId,
      String vehicleRegistration,
      Reservation reservation,
      long ingestionId,
      Instant keepIfMovedSince) {
    if (reservation == null || reservation.amount() == null || reservation.amount().signum() <= 0) {
      return false;
    }
    Lead lead =
        leads
            .findById(leadId)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "No such lead"));
    Instant now = clock.instant();
    String vrm = safeVrm(vehicleRegistration);
    return reservations.record(
        lead,
        vrm != null && vrm.matches("[A-Z0-9]{2,10}") ? vrm : null,
        reservation.amount(),
        reservation.reservedAt() == null ? now : reservation.reservedAt(),
        ingestionId,
        now,
        keepIfMovedSince);
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void noteProviderUpdate(long leadId, String note) {
    if (note == null || note.isBlank()) {
      return;
    }
    Lead lead =
        leads
            .findById(leadId)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "No such lead"));
    // A comment only: the provider never moves a stage, an owner or a status (ADR-132 D2). It does
    // bring a hidden lead back to the board, like any news from the customer (ADR-163).
    Instant now = clock.instant();
    messages.save(new LeadMessage(lead, "NOTE", "INBOUND", null, note, now));
    returns.customerBack(lead, now);
  }

  private long currentDealership() {
    return identity
        .currentUser()
        .map(IdentityPort.CurrentUser::dealershipId)
        .orElseGet(
            () ->
                com.cargem.platform.api.tenancy.CurrentDealership.get()
                    .orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED)));
  }

  @Override
  @Transactional(readOnly = true)
  public java.util.List<KnownCustomer> customersMatching(String email, String phone) {
    String e = safeEmail(email);
    String p = safePhone(phone);
    if (e == null && p == null) {
      return java.util.List.of();
    }
    java.util.Set<Long> ids = capture.matchIds(e, p == null ? null : LeadCaptureService.toE164(p));
    return customers.findAllById(ids).stream()
        .limit(5)
        .map(c -> new KnownCustomer(c.getPublicId().toString(), c.displayName()))
        .toList();
  }

  /** The parser's source when the dealership has it active, otherwise EMAIL (EP-MAIL rules). */
  private LeadSource resolveSource(String code) {
    if (code != null) {
      var found = sources.findByCodeAndActiveTrue(code.toUpperCase(Locale.ROOT));
      if (found.isPresent()) {
        return found.get();
      }
    }
    return sources
        .findByCodeAndActiveTrue(FALLBACK_SOURCE)
        .or(() -> sources.findByCodeAndActiveTrue("OTHER"))
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "No EMAIL lead source"));
  }

  // A parsed value that fails validation is dropped, not fatal: extraction is best-effort
  // (INT-R-23).
  private static String safeEmail(String value) {
    try {
      return LeadCaptureService.normaliseEmail(value);
    } catch (DomainException ex) {
      return null;
    }
  }

  private static String safePhone(String value) {
    try {
      return LeadCaptureService.normalisePhone(value);
    } catch (DomainException ex) {
      return null;
    }
  }

  private static String safeVrm(String value) {
    try {
      return LeadCaptureService.normaliseVrm(value);
    } catch (DomainException ex) {
      return null;
    }
  }
}
