package com.cargem.documents.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.crm.api.LeadDocumentsPort;
import com.cargem.documents.api.CustomerDocumentDtos;
import com.cargem.documents.api.CustomerDocumentDtos.Finance;
import com.cargem.documents.api.CustomerDocumentDtos.FinanceHistory;
import com.cargem.identity.api.IdentityPort;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The finance application tracker on a lead and its IDD gate (M-CUSTOMER-DOCUMENTS §5, ADR-122).
 * Only the tracker the gate needs: no lender integration, affordability or commission (OD-002).
 *
 * <p>Until a lead's first move there is no row: the application reads as {@code NOT_STARTED}.
 * Leaving {@code NOT_STARTED} needs an acknowledged IDD inside its validity (FIN-R-1), and the row
 * names the acknowledgement it relied on.
 */
@Service
public class FinanceApplicationService {

  static final Map<String, List<String>> NEXT =
      Map.of(
          "NOT_STARTED", List.of("IN_PROGRESS"),
          "IN_PROGRESS", List.of("APPROVED", "DECLINED", "WITHDRAWN"),
          "APPROVED", List.of("IN_PROGRESS", "WITHDRAWN"),
          "DECLINED", List.of("IN_PROGRESS", "WITHDRAWN"),
          "WITHDRAWN", List.of());

  private final JdbcTemplate jdbc;
  private final IdentityPort identity;
  private final AuditPort audit;
  private final LeadDocumentsPort crm;
  private final CustomerDocumentService documents;
  private final Clock clock;

  public FinanceApplicationService(
      JdbcTemplate jdbc,
      IdentityPort identity,
      AuditPort audit,
      LeadDocumentsPort crm,
      CustomerDocumentService documents,
      Clock clock) {
    this.jdbc = jdbc;
    this.identity = identity;
    this.audit = audit;
    this.crm = crm;
    this.documents = documents;
    this.clock = clock;
  }

  /** The lead's Customer documents card, with its finance application. */
  @Transactional
  public CustomerDocumentDtos.LeadDocuments leadCard(String leadPublicId) {
    CustomerDocumentDtos.LeadDocuments card = documents.forLead(leadPublicId);
    if (card.customerPublicId() == null) {
      return card;
    }
    return new CustomerDocumentDtos.LeadDocuments(
        card.customerPublicId(),
        card.customerName(),
        card.hasEmail(),
        card.hasMobile(),
        card.doNotContact(),
        card.idd(),
        card.documents(),
        card.messages(),
        forLead(leadPublicId),
        card.messageOptions(),
        card.documentOptions());
  }

  /** EP-DOC-014, with the customer's finance applications. */
  @Transactional(readOnly = true)
  public CustomerDocumentDtos.CustomerDocuments customerRepository(String customerPublicId) {
    LeadDocumentsPort.CustomerRef c =
        crm.customer(customerPublicId)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Customer not found"));
    long d = me().dealershipId();
    boolean canStart = documents.validIddAcknowledgement(d, c.customerId()).isPresent();
    List<Finance> applications = new ArrayList<>();
    jdbc.query(
        "SELECT * FROM finance_applications WHERE dealership_id = ? AND customer_id = ?"
            + " ORDER BY created_at DESC, id DESC",
        rs -> {
          applications.add(
              view(
                  d,
                  rs.getLong("id"),
                  rs.getString("public_id"),
                  rs.getString("status"),
                  rs.getLong("version"),
                  canStart));
        },
        d,
        c.customerId());
    return documents.forCustomer(customerPublicId, applications);
  }

  /** EP-DOC-018. */
  @Transactional(readOnly = true)
  public Finance forLead(String leadPublicId) {
    LeadDocumentsPort.LeadContext lead = crm.requireVisibleLead(leadPublicId);
    long d = lead.dealershipId();
    boolean canStart =
        lead.customerId() != null
            && documents.validIddAcknowledgement(d, lead.customerId()).isPresent();
    Optional<Map<String, Object>> open = openApplication(d, lead.leadId(), false);
    if (open.isEmpty()) {
      return new Finance(null, "NOT_STARTED", 0, canStart, NEXT.get("NOT_STARTED"), List.of());
    }
    Map<String, Object> row = open.get();
    return view(
        d,
        ((Number) row.get("id")).longValue(),
        row.get("public_id").toString(),
        (String) row.get("status"),
        ((Number) row.get("version")).longValue(),
        canStart);
  }

  /** EP-DOC-019. */
  @Transactional
  public Finance change(String leadPublicId, CustomerDocumentDtos.ChangeFinanceStatus body) {
    LeadDocumentsPort.LeadContext lead = crm.requireVisibleLead(leadPublicId);
    long d = lead.dealershipId();
    if (lead.customerId() == null) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "Add the customer's details to this lead first");
    }
    // Serialise changes to one lead's application (lock the lead, then the application).
    jdbc.queryForList(
        "SELECT id FROM leads WHERE id = ? AND dealership_id = ? FOR UPDATE",
        Long.class,
        lead.leadId(),
        d);
    Optional<Map<String, Object>> open = openApplication(d, lead.leadId(), true);
    String from = open.map(r -> (String) r.get("status")).orElse("NOT_STARTED");
    long version = open.map(r -> ((Number) r.get("version")).longValue()).orElse(0L);
    if (body.version() != version) {
      throw new DomainException(ErrorCode.VERSION_CONFLICT);
    }
    String to = body.status();
    if (!NEXT.getOrDefault(from, List.of()).contains(to)) {
      throw new DomainException(
          ErrorCode.INVALID_TRANSITION,
          "A finance application cannot move from " + label(from) + " to " + label(to) + ".");
    }
    Instant now = clock.instant();
    long actor = me().id();
    long applicationId;
    if (open.isEmpty()) {
      long acknowledgement =
          documents
              .validIddAcknowledgement(d, lead.customerId())
              .orElseThrow(() -> new DomainException(ErrorCode.IDD_NOT_ACKNOWLEDGED));
      try {
        applicationId =
            jdbc.queryForObject(
                "INSERT INTO finance_applications (dealership_id, lead_id, customer_id, status,"
                    + " idd_acknowledgement_id, version, created_at, updated_at)"
                    + " VALUES (?, ?, ?, ?, ?, 1, ?, ?) RETURNING id",
                Long.class,
                d,
                lead.leadId(),
                lead.customerId(),
                to,
                acknowledgement,
                CustomerDocumentService.ts(now),
                CustomerDocumentService.ts(now));
      } catch (DuplicateKeyException ex) {
        throw new DomainException(ErrorCode.VERSION_CONFLICT);
      }
    } else {
      applicationId = ((Number) open.get().get("id")).longValue();
      jdbc.update(
          "UPDATE finance_applications SET status = ?, version = version + 1, updated_at = ?"
              + " WHERE id = ?",
          to,
          CustomerDocumentService.ts(now),
          applicationId);
    }
    String note = body.note() == null || body.note().isBlank() ? null : body.note().strip();
    jdbc.update(
        "INSERT INTO finance_application_history (dealership_id, application_id, from_status,"
            + " to_status, note, actor_id, changed_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
        d,
        applicationId,
        from,
        to,
        note,
        actor,
        CustomerDocumentService.ts(now));
    audit.record(
        AuditAction.FINANCE_APPLICATION_CHANGED,
        "FINANCE_APPLICATION",
        applicationId,
        null,
        null,
        Map.of("from", from, "to", to, "note", note != null));
    return forLead(leadPublicId);
  }

  private Optional<Map<String, Object>> openApplication(long d, long leadId, boolean lock) {
    return jdbc
        .queryForList(
            "SELECT id, public_id, status, version FROM finance_applications"
                + " WHERE dealership_id = ? AND lead_id = ? AND status <> 'WITHDRAWN'"
                + (lock ? " FOR UPDATE" : ""),
            d,
            leadId)
        .stream()
        .findFirst();
  }

  private Finance view(
      long d, long id, String publicId, String status, long version, boolean canStart) {
    List<Object[]> raw = new ArrayList<>();
    Set<Long> people = new HashSet<>();
    jdbc.query(
        "SELECT * FROM finance_application_history WHERE application_id = ?"
            + " ORDER BY changed_at DESC, id DESC",
        rs -> {
          Long actor = rs.getObject("actor_id") == null ? null : rs.getLong("actor_id");
          if (actor != null) {
            people.add(actor);
          }
          raw.add(
              new Object[] {
                rs.getString("from_status"),
                rs.getString("to_status"),
                rs.getString("note"),
                actor,
                CustomerDocumentService.instant(rs, "changed_at")
              });
        },
        id);
    Map<Long, String> names = people.isEmpty() ? Map.of() : identity.displayNames(people, d);
    List<FinanceHistory> history =
        raw.stream()
            .map(
                r ->
                    new FinanceHistory(
                        (String) r[0],
                        (String) r[1],
                        (String) r[2],
                        r[3] == null ? null : names.getOrDefault((Long) r[3], "A former colleague"),
                        (Instant) r[4]))
            .toList();
    return new Finance(
        publicId, status, version, canStart, NEXT.getOrDefault(status, List.of()), history);
  }

  private static String label(String status) {
    return switch (status) {
      case "NOT_STARTED" -> "Not started";
      case "IN_PROGRESS" -> "In progress";
      case "APPROVED" -> "Approved";
      case "DECLINED" -> "Declined";
      case "WITHDRAWN" -> "Withdrawn";
      default -> status;
    };
  }

  private IdentityPort.CurrentUser me() {
    return identity.currentUser().orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED));
  }
}
