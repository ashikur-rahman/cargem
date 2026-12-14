package com.cargem.crm.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.crm.api.LeadIntakeDtos;
import com.cargem.crm.internal.domain.Customer;
import com.cargem.crm.internal.domain.Lead;
import com.cargem.crm.internal.domain.LeadIntake;
import com.cargem.crm.internal.domain.LeadMessage;
import com.cargem.crm.internal.domain.LeadSource;
import com.cargem.crm.internal.domain.PipelineStage;
import com.cargem.crm.internal.repo.CustomerRepository;
import com.cargem.crm.internal.repo.LeadIntakeRepository;
import com.cargem.crm.internal.repo.LeadMessageRepository;
import com.cargem.crm.internal.repo.LeadRepository;
import com.cargem.crm.internal.repo.LeadSourceRepository;
import com.cargem.crm.internal.repo.PipelineStageRepository;
import com.cargem.identity.api.IdentityPort;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * One intake path for a partner push (ADR-092). The caller supplies an enquiry; the platform
 * decides the customer, the duplicate outcome and the stage.
 */
@Service
public class LeadIntakeService {

  private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
  private static final String LEAD_BOARD = "LEAD";
  private static final String NEW_LEAD = "NEW_LEAD";

  private final LeadIntakeRepository intake;
  private final CustomerRepository customers;
  private final LeadRepository leads;
  private final LeadSourceRepository sources;
  private final PipelineStageRepository stages;
  private final LeadMessageRepository messages;
  private final IdentityPort identity;
  private final AuditPort audit;
  private final ObjectMapper json;
  private final Clock clock;

  public LeadIntakeService(
      LeadIntakeRepository intake,
      CustomerRepository customers,
      LeadRepository leads,
      LeadSourceRepository sources,
      PipelineStageRepository stages,
      LeadMessageRepository messages,
      IdentityPort identity,
      AuditPort audit,
      ObjectMapper json,
      Clock clock) {
    this.intake = intake;
    this.customers = customers;
    this.leads = leads;
    this.sources = sources;
    this.stages = stages;
    this.messages = messages;
    this.identity = identity;
    this.audit = audit;
    this.json = json;
    this.clock = clock;
  }

  @Transactional
  public LeadIntakeDtos.LeadIntakeResponse push(
      ApiKeyService.AuthenticatedClient client,
      LeadIntakeDtos.LeadIntakeRequest request,
      String idempotencyKey) {

    Instant now = clock.instant();
    String externalRef = request.externalRef().trim();
    String payload = serialise(request);
    String requestHash = ApiKeyService.sha256(payload);

    Optional<LeadIntake> byReference =
        intake.findByClientIdAndExternalRef(client.id(), externalRef);
    if (byReference.isPresent()) {
      return replay(byReference.get(), requestHash, externalRef);
    }
    if (idempotencyKey != null && !idempotencyKey.isBlank()) {
      Optional<LeadIntake> byKey =
          intake.findByClientIdAndIdempotencyKey(client.id(), idempotencyKey.trim());
      if (byKey.isPresent()) {
        return replay(byKey.get(), requestHash, externalRef);
      }
    }

    if (request.receivedAt() != null
        && request.receivedAt().isAfter(now.plus(Duration.ofMinutes(5)))) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "receivedAt is in the future");
    }

    String email = normaliseEmail(request.customer().email());
    String phone = normalisePhone(request.customer().phone());
    if (email == null && phone == null) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "customer.phone or customer.email is required");
    }

    LeadSource source =
        sources
            .findByCodeAndActiveTrue(request.source().trim().toUpperCase(Locale.ROOT))
            .orElseThrow(
                () -> new DomainException(ErrorCode.VALIDATION_FAILED, "Unknown lead source"));
    PipelineStage stage =
        stages
            .findByBoardAndCode(LEAD_BOARD, NEW_LEAD)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "NEW_LEAD stage missing"));

    Optional<Customer> matched = matchCustomer(email, phone);
    String vrm = normaliseVrm(request.vehicle() == null ? null : request.vehicle().vrm());

    if (matched.isPresent() && vrm != null) {
      List<Lead> duplicate =
          leads.findOpenByCustomerAndVehicle(matched.get().getId(), vrm, PageRequest.of(0, 1));
      if (!duplicate.isEmpty()) {
        Lead existing = duplicate.get(0);
        intake.save(
            new LeadIntake(
                client.id(),
                externalRef,
                trimmed(idempotencyKey),
                requestHash,
                payload,
                LeadIntake.Status.DUPLICATE,
                existing.getId(),
                client.sandbox(),
                now));
        audit.recordForActor(
            0L,
            "api:" + client.publicId(),
            AuditAction.LEAD_CREATED,
            "LEAD",
            existing.getId(),
            "duplicate intake from API client");
        return new LeadIntakeDtos.LeadIntakeResponse(
            externalRef,
            existing.getPublicId().toString(),
            matched.get().getPublicId().toString(),
            "DUPLICATE",
            existing.getPublicId().toString(),
            now);
      }
    }

    Customer customer =
        matched.orElseGet(
            () ->
                customers.save(
                    new Customer(
                        request.customer().firstName(),
                        request.customer().lastName(),
                        email,
                        phone)));

    // A partner client has no primary site: the lead is at its dealership's default site (V22).
    Lead lead =
        new Lead(
            customer, source, stage, identity.siteForNewRecords(client.dealershipId(), null), now);
    lead.setVehicleVrm(vrm, now);
    lead.setSandbox(client.sandbox());
    leads.save(lead);

    if (request.message() != null) {
      String body = firstNonBlank(request.message().body(), request.message().subject());
      if (body != null) {
        messages.save(
            new LeadMessage(
                lead, "EMAIL", "INBOUND", trimmed(request.message().subject()), body, now));
      }
    }

    intake.save(
        new LeadIntake(
            client.id(),
            externalRef,
            trimmed(idempotencyKey),
            requestHash,
            payload,
            LeadIntake.Status.CREATED,
            lead.getId(),
            client.sandbox(),
            now));

    audit.recordForActor(
        0L,
        "api:" + client.publicId(),
        AuditAction.LEAD_CREATED,
        "LEAD",
        lead.getId(),
        "lead created by API client");

    return new LeadIntakeDtos.LeadIntakeResponse(
        externalRef,
        lead.getPublicId().toString(),
        customer.getPublicId().toString(),
        "CREATED",
        null,
        now);
  }

  @Transactional(readOnly = true)
  public LeadIntakeDtos.LeadStatusResponse find(
      ApiKeyService.AuthenticatedClient client, String externalRef) {
    LeadIntake row =
        intake
            .findByClientIdAndExternalRef(client.id(), externalRef)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Unknown externalRef"));
    Lead lead = row.getLeadId() == null ? null : leads.findById(row.getLeadId()).orElse(null);
    return new LeadIntakeDtos.LeadStatusResponse(
        row.getExternalRef(),
        lead == null ? null : lead.getPublicId().toString(),
        row.getStatus(),
        lead == null ? null : lead.getStage().getCode(),
        row.getReceivedAt(),
        lead == null ? null : lead.getUpdatedAt());
  }

  private LeadIntakeDtos.LeadIntakeResponse replay(
      LeadIntake row, String requestHash, String externalRef) {
    if (!row.getRequestHash().equals(requestHash)) {
      throw new DomainException(
          ErrorCode.IDEMPOTENCY_KEY_REUSED,
          "This externalRef or idempotency key was already used with a different request");
    }
    Lead lead = row.getLeadId() == null ? null : leads.findById(row.getLeadId()).orElse(null);
    return new LeadIntakeDtos.LeadIntakeResponse(
        externalRef,
        lead == null ? null : lead.getPublicId().toString(),
        lead == null ? null : lead.getCustomer().getPublicId().toString(),
        row.getStatus(),
        "DUPLICATE".equals(row.getStatus()) && lead != null ? lead.getPublicId().toString() : null,
        row.getReceivedAt());
  }

  private Optional<Customer> matchCustomer(String email, String phone) {
    Optional<Customer> byEmail =
        email == null ? Optional.empty() : customers.findFirstByEmailAndDeletedAtIsNull(email);
    if (byEmail.isPresent()) {
      return byEmail;
    }
    return phone == null
        ? Optional.empty()
        : customers
            .findFirstByPhoneAndDeletedAtIsNull(phone)
            .or(() -> customers.findFirstByMobileAndDeletedAtIsNull(phone));
  }

  private String serialise(LeadIntakeDtos.LeadIntakeRequest request) {
    try {
      return json.writeValueAsString(request);
    } catch (JsonProcessingException ex) {
      throw new DomainException(ErrorCode.MALFORMED_REQUEST, "The request could not be parsed");
    }
  }

  static String normaliseEmail(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    String email = value.trim().toLowerCase(Locale.ROOT);
    if (!EMAIL.matcher(email).matches()) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "customer.email is not a valid address");
    }
    return email;
  }

  static String normalisePhone(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    String digits = value.replaceAll("[^0-9+]", "");
    if (digits.startsWith("+")) {
      digits = "+" + digits.substring(1).replace("+", "");
    }
    String bare = digits.replace("+", "");
    if (bare.length() < 7 || bare.length() > 15) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "customer.phone is not a valid number");
    }
    return digits;
  }

  static String normaliseVrm(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    String vrm = value.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
    return vrm.isEmpty() ? null : vrm;
  }

  private static String trimmed(String value) {
    return value == null || value.isBlank() ? null : value.trim();
  }

  private static String firstNonBlank(String first, String second) {
    if (first != null && !first.isBlank()) {
      return first.trim();
    }
    return second == null || second.isBlank() ? null : second.trim();
  }
}
