package com.cargem.documents.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.crm.api.LeadDocumentsPort;
import com.cargem.documents.api.CustomerDocumentDtos;
import com.cargem.documents.api.CustomerDocumentDtos.Delivery;
import com.cargem.documents.api.CustomerDocumentDtos.Document;
import com.cargem.documents.api.CustomerDocumentDtos.Evidence;
import com.cargem.documents.api.CustomerDocumentDtos.Idd;
import com.cargem.documents.api.TemplateDtos;
import com.cargem.documents.api.TemplateDtos.Field;
import com.cargem.identity.api.IdentityPort;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import com.cargem.platform.config.CargemProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Issuing customer documents from a lead, delivering their links, sending template messages, and
 * the views of what a customer was sent (M-CUSTOMER-DOCUMENTS §3, §4, §6, §10; ADR-120, ADR-121).
 *
 * <p>An issued document freezes its text: it is rendered once from the template version current at
 * issue, and that version is pinned. Re-sending re-uses the same document and issues a fresh link,
 * revoking the old one (IDD-R-3). The link token is returned once and never stored (LINK-R-2).
 */
@Service
public class CustomerDocumentService {

  static final String IDD = "IDD";

  /** How long an acknowledged IDD counts for finance (OD-CDOC-1, default until answered). */
  static final Duration IDD_VALIDITY = Duration.ofDays(90);

  /** The customer has given the document's consent: by acknowledging it or by signing it. */
  static final Set<String> COMPLETE = Set.of("ACKNOWLEDGED", "SIGNED");

  private static final TypeReference<List<List<List<Integer>>>> STROKES = new TypeReference<>() {};

  /** Messages that are not sent by hand: the link carrier, and the request that needs uploads. */
  private static final Set<String> NOT_SENT_BY_HAND =
      Set.of(StarterCatalogue.DOCUMENT_LINK, "DOCUMENT_REQUEST");

  private static final ZoneId LONDON = ZoneId.of("Europe/London");
  private static final DateTimeFormatter TODAY =
      DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.UK);
  private static final TypeReference<List<Field>> FIELD_LIST = new TypeReference<>() {};
  private static final TypeReference<List<TemplateDtos.Block>> BLOCK_LIST =
      new TypeReference<>() {};

  private final JdbcTemplate jdbc;
  private final IdentityPort identity;
  private final AuditPort audit;
  private final ObjectMapper json;
  private final LeadDocumentsPort crm;
  private final DocumentTemplateService templates;
  private final CargemProperties properties;
  private final Clock clock;

  public CustomerDocumentService(
      JdbcTemplate jdbc,
      IdentityPort identity,
      AuditPort audit,
      ObjectMapper json,
      LeadDocumentsPort crm,
      DocumentTemplateService templates,
      CargemProperties properties,
      Clock clock) {
    this.jdbc = jdbc;
    this.identity = identity;
    this.audit = audit;
    this.json = json;
    this.crm = crm;
    this.templates = templates;
    this.properties = properties;
    this.clock = clock;
  }

  // ---------------------------------------------------------------- lead card (EP-DOC-018 view)

  /** Everything the lead's Customer documents card shows. */
  @Transactional
  public CustomerDocumentDtos.LeadDocuments forLead(String leadPublicId) {
    LeadDocumentsPort.LeadContext lead = crm.requireVisibleLead(leadPublicId);
    long d = lead.dealershipId();
    templates.ensureSeeded(d);
    List<CustomerDocumentDtos.MessageOption> options = messageOptions(d);
    List<CustomerDocumentDtos.DocumentOption> documentOptions = documentOptions(d);
    if (lead.customerId() == null) {
      return new CustomerDocumentDtos.LeadDocuments(
          null,
          lead.customerFullName(),
          false,
          false,
          lead.doNotContact(),
          new Idd("NOT_SENT", null, null, null),
          List.of(),
          List.of(),
          null,
          options,
          documentOptions);
    }
    long customer = lead.customerId();
    return new CustomerDocumentDtos.LeadDocuments(
        lead.customerPublicId(),
        lead.customerFullName(),
        notBlank(lead.customerEmail()),
        notBlank(lead.customerMobile()),
        lead.doNotContact(),
        iddOf(d, customer),
        documents(d, customer),
        messages(d, customer),
        null,
        options,
        documentOptions);
  }

  /** EP-DOC-014: the customer's repository, whichever lead each record came from. */
  @Transactional(readOnly = true)
  public CustomerDocumentDtos.CustomerDocuments forCustomer(
      String customerPublicId, List<CustomerDocumentDtos.Finance> finance) {
    LeadDocumentsPort.CustomerRef c =
        crm.customer(customerPublicId)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Customer not found"));
    long d = me().dealershipId();
    return new CustomerDocumentDtos.CustomerDocuments(
        c.customerPublicId(),
        iddOf(d, c.customerId()),
        documents(d, c.customerId()),
        messages(d, c.customerId()),
        finance);
  }

  // ---------------------------------------------------------------- IDD (EP-DOC-013)

  @Transactional
  public CustomerDocumentDtos.Issued sendIdd(
      String leadPublicId, CustomerDocumentDtos.SendIdd body) {
    LeadDocumentsPort.LeadContext lead = crm.requireVisibleLead(leadPublicId);
    long d = lead.dealershipId();
    String channel = body.channel();
    String from = requireReachable(lead, channel);
    templates.ensureSeeded(d);
    TemplateRow idd = currentTemplate(d, IDD);
    requireUsable(idd, "DOCUMENT");
    // The administrator decides on the template whether the customer acknowledges or signs; both
    // count as the credit-check consent (ADR-122, ADR-123). One of them must be asked for.
    if (!idd.signatureRequired() && !idd.acknowledgementRequired()) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED,
          "The IDD template must ask the customer to acknowledge or sign it. Change it in"
              + " Document templates.");
    }

    Instant now = clock.instant();
    // One customer at a time: concurrent sends must not issue two documents (IDD-R-3).
    jdbc.queryForList(
        "SELECT id FROM customers WHERE id = ? AND dealership_id = ? FOR UPDATE",
        Long.class,
        lead.customerId(),
        d);
    Optional<IssuedRow> latest = latestIdd(d, lead.customerId());
    if (latest.isPresent() && COMPLETE.contains(latest.get().status())) {
      Instant at = latest.get().completedAt();
      if (at != null && at.plus(IDD_VALIDITY).isAfter(now)) {
        throw new DomainException(
            ErrorCode.VALIDATION_FAILED,
            "The customer has already given consent on the IDD. It is valid until "
                + TODAY.format(at.plus(IDD_VALIDITY).atZone(LONDON))
                + ".");
      }
    }
    long documentId;
    boolean issuedNow;
    if (latest.isPresent()
        && Set.of("PENDING", "SENT", "VIEWED", "EXPIRED").contains(latest.get().status())
        && latest.get().templateVersionId() == idd.versionId()) {
      documentId = latest.get().id();
      issuedNow = false;
    } else {
      if (latest.isPresent()
          && Set.of("PENDING", "SENT", "VIEWED", "EXPIRED").contains(latest.get().status())) {
        // The wording changed since it was sent: the old copy is withdrawn, not silently reworded.
        cancelRow(latest.get().id(), "Replaced by a newer version of the template", now);
      }
      documentId = issue(lead, idd, Map.of(), now);
      issuedNow = true;
    }
    return deliver(lead, documentId, idd, channel, from, issuedNow, now);
  }

  // ---------------------------------------------------------------- documents (EP-DOC-017)

  /**
   * Issues a document template from the lead with the salesperson's fields, freezes it and delivers
   * its link (DOC-01, DST-R-1); or re-delivers an outstanding one on a new link, revoking the old.
   */
  @Transactional
  public CustomerDocumentDtos.Issued issueDocument(
      String leadPublicId, CustomerDocumentDtos.IssueDocument body) {
    LeadDocumentsPort.LeadContext lead = crm.requireVisibleLead(leadPublicId);
    long d = lead.dealershipId();
    String channel = body.channel();
    String from = requireReachable(lead, channel);
    templates.ensureSeeded(d);
    Instant now = clock.instant();
    if (notBlank(body.documentPublicId())) {
      UUID id = uuid(body.documentPublicId());
      List<Map<String, Object>> rows =
          jdbc.queryForList(
              "SELECT id, template_code, status, expires_at FROM generated_documents"
                  + " WHERE public_id = ? AND dealership_id = ? AND customer_id = ? FOR UPDATE",
              id,
              d,
              lead.customerId());
      if (rows.isEmpty()) {
        throw new DomainException(ErrorCode.NOT_FOUND, "Document not found");
      }
      Map<String, Object> row = rows.get(0);
      String code = (String) row.get("template_code");
      if (IDD.equals(code)) {
        throw new DomainException(
            ErrorCode.VALIDATION_FAILED, "Send the IDD from its own panel on the lead");
      }
      if (!Set.of("PENDING", "SENT", "VIEWED", "EXPIRED").contains(row.get("status"))) {
        throw new DomainException(
            ErrorCode.VALIDATION_FAILED,
            "Only a document the customer has not completed can be sent again");
      }
      TemplateRow t = currentTemplate(d, code);
      return deliver(lead, ((Number) row.get("id")).longValue(), t, channel, from, false, now);
    }
    if (!notBlank(body.templateCode())) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "Choose a document");
    }
    TemplateRow t = currentTemplate(d, body.templateCode());
    requireUsable(t, "DOCUMENT");
    if (IDD.equals(t.code())) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "Send the IDD from its own panel on the lead");
    }
    long documentId = issue(lead, t, body.values() == null ? Map.of() : body.values(), now);
    return deliver(lead, documentId, t, channel, from, true, now);
  }

  /** The lead may be contacted on this channel; returns the sender address for an email. */
  String requireReachable(LeadDocumentsPort.LeadContext lead, String channel) {
    if (lead.customerId() == null) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "Add the customer's details to this lead first");
    }
    if (lead.doNotContact()) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "This customer asked not to be contacted");
    }
    if ("WHATSAPP".equals(channel) && !notBlank(lead.customerMobile())) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "This customer has no mobile number for WhatsApp");
    }
    if ("EMAIL".equals(channel)) {
      if (!notBlank(lead.customerEmail())) {
        throw new DomainException(
            ErrorCode.VALIDATION_FAILED,
            "This customer has no email address. Copy the link or use WhatsApp instead.");
      }
      return senderAddress();
    }
    return null;
  }

  /**
   * Puts a document in the customer's hands: a fresh link (the previous one revoked), the link
   * carried by the Document link email from the salesperson's address, or shown once to copy or
   * open in WhatsApp; the delivery and the audit trail recorded.
   */
  private CustomerDocumentDtos.Issued deliver(
      LeadDocumentsPort.LeadContext lead,
      long documentId,
      TemplateRow template,
      String channel,
      String from,
      boolean issuedNow,
      Instant now) {
    long d = lead.dealershipId();
    String token = CustomerLinks.newToken();
    int days = template.linkValidDays() == null ? 14 : template.linkValidDays();
    Instant expires = now.plus(Duration.ofDays(days));
    long linkId = newLink(d, documentId, token, expires, now);
    String url = linkUrl(token);
    jdbc.update(
        "UPDATE generated_documents SET status = CASE WHEN status IN ('PENDING', 'EXPIRED')"
            + " THEN 'SENT' ELSE status END, sent_at = COALESCE(sent_at, ?), expires_at = ?,"
            + " version = version + 1, updated_at = ? WHERE id = ?",
        ts(now),
        ts(expires),
        ts(now),
        documentId);

    IssuedRow doc = issuedRow(d, documentId).orElseThrow();
    TemplateRow carrier = currentTemplate(d, StarterCatalogue.DOCUMENT_LINK);
    Map<String, String> system = systemValues(lead, doc.reference(), url);
    TemplateEngine.Resolved r = TemplateEngine.resolver(system, carrier.fields(), Map.of(), false);
    String subject = TemplateEngine.renderLine(carrier.subject(), r);
    String text = TemplateEngine.renderText(carrier.body(), r);

    String whatsapp = null;
    String shownLink = null;
    if ("EMAIL".equals(channel)) {
      String html = TemplateEngine.renderHtml(carrier.body(), r);
      // The link is a credential: the stored copy says a link went, never what it was (LINK-R-2).
      String recorded =
          TemplateEngine.renderText(
              carrier.body(),
              TemplateEngine.resolver(
                  systemValues(lead, doc.reference(), "[secure link]"),
                  carrier.fields(),
                  Map.of(),
                  false));
      long message =
          crm.queueEmail(
              lead.leadPublicId(),
              from,
              myName(),
              lead.customerEmail(),
              subject,
              text,
              html,
              recorded);
      recordDelivery(
          d,
          documentId,
          linkId,
          message,
          lead,
          carrier,
          "EMAIL",
          lead.customerEmail(),
          subject,
          recorded,
          Map.of(),
          "QUEUED");
    } else {
      shownLink = url;
      whatsapp = "WHATSAPP".equals(channel) ? text : null;
      recordDelivery(
          d,
          documentId,
          linkId,
          null,
          lead,
          carrier,
          "WHATSAPP".equals(channel) ? "WHATSAPP_CLICK" : "LINK_COPIED",
          "WHATSAPP".equals(channel) ? lead.customerMobile() : null,
          null,
          null,
          Map.of(),
          "SHARED");
    }
    if (issuedNow) {
      audit.record(
          AuditAction.DOCUMENT_ISSUED,
          "GENERATED_DOCUMENT",
          documentId,
          null,
          null,
          Map.of(
              "template",
              template.code(),
              "versionNo",
              template.versionNo(),
              "reference",
              doc.reference()));
    }
    audit.record(
        AuditAction.DOCUMENT_SENT,
        "GENERATED_DOCUMENT",
        documentId,
        null,
        null,
        Map.of("channel", channel, "reference", doc.reference(), "linkId", linkId));
    Document view =
        documents(d, lead.customerId()).stream()
            .filter(x -> x.publicId().equals(doc.publicId().toString()))
            .findFirst()
            .orElseThrow();
    return new CustomerDocumentDtos.Issued(view, shownLink, whatsapp);
  }

  // ---------------------------------------------------------------- messages (EP-DOC-015)

  @Transactional
  public Delivery sendMessage(String leadPublicId, CustomerDocumentDtos.SendMessage body) {
    LeadDocumentsPort.LeadContext lead = crm.requireVisibleLead(leadPublicId);
    long d = lead.dealershipId();
    if (lead.customerId() == null) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "Add the customer's details to this lead first");
    }
    if (lead.doNotContact()) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "This customer asked not to be contacted");
    }
    if (!notBlank(lead.customerEmail())) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "This customer has no email address");
    }
    templates.ensureSeeded(d);
    TemplateRow t = currentTemplate(d, body.templateCode());
    requireUsable(t, "MESSAGE");
    if (NOT_SENT_BY_HAND.contains(t.code())) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "This message is sent automatically");
    }
    TemplateEngine.Checked checked =
        checkFields(t, body.values() == null ? Map.of() : body.values());
    String from = senderAddress();
    Map<String, String> system = systemValues(lead, null, null);
    TemplateEngine.Resolved r =
        TemplateEngine.resolver(system, t.fields(), checked.values(), false);
    String subject = TemplateEngine.renderLine(t.subject(), r);
    String text = TemplateEngine.renderText(t.body(), r);
    String html = TemplateEngine.renderHtml(t.body(), r);
    long message =
        crm.queueEmail(
            lead.leadPublicId(), from, myName(), lead.customerEmail(), subject, text, html, text);
    recordDelivery(
        d,
        null,
        null,
        message,
        lead,
        t,
        "EMAIL",
        lead.customerEmail(),
        subject,
        text,
        checked.values(),
        "QUEUED");
    audit.record(
        AuditAction.TEMPLATE_MESSAGE_SENT,
        "LEAD",
        lead.leadId(),
        null,
        null,
        Map.of("template", t.code(), "versionNo", t.versionNo()));
    return messages(d, lead.customerId()).get(0);
  }

  // ---------------------------------------------------------------- cancel (EP-DOC-016)

  @Transactional
  public Document cancel(String documentPublicId, CustomerDocumentDtos.Cancel body) {
    long d = me().dealershipId();
    UUID id = uuid(documentPublicId);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT g.id, g.customer_id, g.status, l.public_id::text AS lead_public_id"
                + " FROM generated_documents g LEFT JOIN leads l ON l.id = g.lead_id"
                + " WHERE g.public_id = ? AND g.dealership_id = ? FOR UPDATE OF g",
            id,
            d);
    if (rows.isEmpty()) {
      throw new DomainException(ErrorCode.NOT_FOUND, "Document not found");
    }
    Map<String, Object> row = rows.get(0);
    if (row.get("lead_public_id") != null) {
      // A salesperson may only cancel what belongs to a lead they can see.
      crm.requireVisibleLead((String) row.get("lead_public_id"));
    }
    String status = (String) row.get("status");
    if (Set.of("ACKNOWLEDGED", "SIGNED", "CANCELLED").contains(status)) {
      throw new DomainException(
          ErrorCode.CANCELLATION_NOT_PERMITTED,
          "An acknowledged, signed or cancelled document cannot be cancelled");
    }
    long docId = ((Number) row.get("id")).longValue();
    cancelRow(docId, body.reason().strip(), clock.instant());
    audit.record(
        AuditAction.DOCUMENT_CANCELLED,
        "GENERATED_DOCUMENT",
        docId,
        null,
        null,
        Map.of("reason", true));
    long customer = ((Number) row.get("customer_id")).longValue();
    return documents(d, customer).stream()
        .filter(x -> x.publicId().equals(id.toString()))
        .findFirst()
        .orElseThrow();
  }

  // ---------------------------------------------------------------- open a copy (EP-DOC-028)

  /**
   * The frozen text exactly as issued, with its status and evidence. A salesperson opens only what
   * belongs to a lead they can see; it is the same record the customer page reads, not a second
   * copy (PROF-R-2).
   */
  @Transactional(readOnly = true)
  public CustomerDocumentDtos.DocumentCopy copy(String documentPublicId) {
    long d = me().dealershipId();
    UUID id = uuid(documentPublicId);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT g.customer_id, g.rendered_blocks::text AS blocks, g.consent_text,"
                + " l.public_id::text AS lead_public_id"
                + " FROM generated_documents g LEFT JOIN leads l ON l.id = g.lead_id"
                + " WHERE g.public_id = ? AND g.dealership_id = ?",
            id,
            d);
    if (rows.isEmpty()) {
      throw new DomainException(ErrorCode.NOT_FOUND, "Document not found");
    }
    Map<String, Object> row = rows.get(0);
    String lead = (String) row.get("lead_public_id");
    if (lead != null) {
      crm.requireVisibleLead(lead);
    }
    return frozenCopy(d, row, id, lead);
  }

  /**
   * The frozen copy of a document by its row id, without the reader's lead check: for the signed
   * PDF kept when the customer completes it through their link (ADR-130), where there is no staff
   * user.
   */
  Optional<CustomerDocumentDtos.DocumentCopy> frozenCopy(long d, long documentId) {
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT g.customer_id, g.public_id, g.rendered_blocks::text AS blocks, g.consent_text,"
                + " l.public_id::text AS lead_public_id"
                + " FROM generated_documents g LEFT JOIN leads l ON l.id = g.lead_id"
                + " WHERE g.id = ? AND g.dealership_id = ?",
            documentId,
            d);
    if (rows.isEmpty()) {
      return Optional.empty();
    }
    Map<String, Object> row = rows.get(0);
    return Optional.of(
        frozenCopy(d, row, (UUID) row.get("public_id"), (String) row.get("lead_public_id")));
  }

  private CustomerDocumentDtos.DocumentCopy frozenCopy(
      long d, Map<String, Object> row, UUID id, String lead) {
    long customer = ((Number) row.get("customer_id")).longValue();
    Document doc =
        documents(d, customer).stream()
            .filter(x -> x.publicId().equals(id.toString()))
            .findFirst()
            .orElseThrow();
    return new CustomerDocumentDtos.DocumentCopy(
        doc,
        dealershipName(d),
        readBlocks((String) row.get("blocks")),
        (String) row.get("consent_text"),
        lead);
  }

  // ---------------------------------------------------------------- shared with finance and public

  /** The newest acknowledgement of an IDD for the customer still inside its validity (FIN-R-1). */
  Optional<Long> validIddAcknowledgement(long d, long customerId) {
    Instant since = clock.instant().minus(IDD_VALIDITY);
    List<Long> ids =
        jdbc.queryForList(
            "SELECT a.id FROM document_acknowledgements a"
                + " JOIN generated_documents g ON g.id = a.generated_document_id"
                + " WHERE a.dealership_id = ? AND a.customer_id = ? AND g.template_code = ?"
                + " AND g.status IN ('ACKNOWLEDGED', 'SIGNED') AND a.acknowledged_at > ?"
                + " ORDER BY a.acknowledged_at DESC LIMIT 1",
            Long.class,
            d,
            customerId,
            IDD,
            ts(since));
    return ids.stream().findFirst();
  }

  /** The IDD state of a customer (IDD-R-9): the most advanced live one. */
  Idd iddOf(long d, long customerId) {
    Optional<IssuedRow> latest = latestIdd(d, customerId);
    if (latest.isEmpty()) {
      return new Idd("NOT_SENT", null, null, null);
    }
    IssuedRow row = latest.get();
    String status = effectiveStatus(row.status(), row.expiresAt());
    Instant validUntil = null;
    if (COMPLETE.contains(status) && row.completedAt() != null) {
      validUntil = row.completedAt().plus(IDD_VALIDITY);
      if (validUntil.isBefore(clock.instant())) {
        status = "EXPIRED";
      }
    }
    return new Idd(status, row.publicId().toString(), row.completedAt(), validUntil);
  }

  /** {@code SENT}/{@code VIEWED} past the link's expiry reads as {@code EXPIRED} (DST-R-2). */
  String effectiveStatus(String status, Instant expiresAt) {
    if (Set.of("PENDING", "SENT", "VIEWED").contains(status)
        && expiresAt != null
        && expiresAt.isBefore(clock.instant())) {
      return "EXPIRED";
    }
    return status;
  }

  /** The pen strokes of a drawn signature, as stored (ADR-123); null when there are none. */
  List<List<List<Integer>>> readStrokes(String text) {
    if (text == null) {
      return null;
    }
    try {
      return json.readValue(text, STROKES);
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("Stored signature strokes are unreadable", e);
    }
  }

  List<TemplateDtos.Block> readBlocks(String text) {
    try {
      return json.readValue(text, BLOCK_LIST);
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("stored document blocks are unreadable", ex);
    }
  }

  String dealershipName(long d) {
    return jdbc.queryForList("SELECT name FROM dealerships WHERE id = ?", String.class, d).stream()
        .findFirst()
        .orElse("");
  }

  // ---------------------------------------------------------------- issuing

  private long issue(
      LeadDocumentsPort.LeadContext lead, TemplateRow t, Map<String, String> values, Instant now) {
    long d = lead.dealershipId();
    TemplateEngine.Checked checked = checkFields(t, values);
    Long id =
        jdbc.queryForObject(
            "SELECT nextval(pg_get_serial_sequence('generated_documents', 'id'))", Long.class);
    String reference = referencePrefix(t.code()) + "-" + String.format(Locale.ROOT, "%06d", id);
    Map<String, String> system = systemValues(lead, reference, null);
    TemplateEngine.Resolved r =
        TemplateEngine.resolver(system, t.fields(), checked.values(), false);
    String title = TemplateEngine.renderLine(t.subject() == null ? t.name() : t.subject(), r);
    String text = TemplateEngine.renderText(t.body(), r);
    List<TemplateDtos.Block> blocks = TemplateEngine.renderBlocks(t.body(), r);
    String consent = t.consentText() == null ? null : TemplateEngine.renderLine(t.consentText(), r);
    // The hash covers exactly what the customer reads and agrees to (IDD-R-8).
    String hash =
        CustomerLinks.sha256(title + "\n\n" + text + "\n" + (consent == null ? "" : consent));
    jdbc.update(
        """
        INSERT INTO generated_documents
          (id, dealership_id, template_id, template_version_id, template_version_no, template_code,
           customer_id, lead_id, subject_type, subject_public_id, reference, title, rendered_text,
           rendered_blocks, field_values, body_sha256, acknowledgement_required, signature_required,
           consent_text, status, issued_by, created_at, updated_at)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'LEAD', ?::uuid, ?, ?, ?, ?::jsonb, ?::jsonb, ?, ?, ?, ?,
                'PENDING', ?, ?, ?)
        """,
        id,
        d,
        t.templateId(),
        t.versionId(),
        t.versionNo(),
        t.code(),
        lead.customerId(),
        lead.leadId(),
        lead.leadPublicId(),
        reference,
        truncate(title, 200),
        text,
        write(blocks),
        write(checked.values()),
        hash,
        t.acknowledgementRequired(),
        t.signatureRequired(),
        consent,
        me().id(),
        ts(now),
        ts(now));
    return id;
  }

  private long newLink(long d, long documentId, String token, Instant expires, Instant now) {
    jdbc.update(
        "UPDATE customer_links SET revoked_at = ?, revoked_reason = 'RESENT'"
            + " WHERE generated_document_id = ? AND revoked_at IS NULL",
        ts(now),
        documentId);
    return jdbc.queryForObject(
        "INSERT INTO customer_links (dealership_id, token_hash, purpose, generated_document_id,"
            + " expires_at, created_by, created_at) VALUES (?, ?, 'DOCUMENT', ?, ?, ?, ?)"
            + " RETURNING id",
        Long.class,
        d,
        CustomerLinks.hash(token),
        documentId,
        ts(expires),
        me().id(),
        ts(now));
  }

  private void cancelRow(long documentId, String reason, Instant now) {
    jdbc.update(
        "UPDATE generated_documents SET status = 'CANCELLED', cancelled_at = ?, cancel_reason = ?,"
            + " version = version + 1, updated_at = ? WHERE id = ?",
        ts(now),
        truncate(reason, 300),
        ts(now),
        documentId);
    jdbc.update(
        "UPDATE customer_links SET revoked_at = ?, revoked_reason = 'CANCELLED'"
            + " WHERE generated_document_id = ? AND revoked_at IS NULL",
        ts(now),
        documentId);
  }

  void recordDelivery(
      long d,
      Long documentId,
      Long linkId,
      Long messageId,
      LeadDocumentsPort.LeadContext lead,
      TemplateRow t,
      String channel,
      String recipient,
      String subject,
      String text,
      Map<String, String> values,
      String status) {
    jdbc.update(
        """
        INSERT INTO document_deliveries
          (dealership_id, generated_document_id, customer_link_id, lead_message_id, customer_id,
           lead_id, template_version_id, template_code, channel, recipient, subject, rendered_text,
           field_values, status, sent_by, sent_at)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?)
        """,
        d,
        documentId,
        linkId,
        messageId,
        lead.customerId(),
        lead.leadId(),
        t.versionId(),
        t.code(),
        channel,
        recipient,
        subject == null ? null : truncate(subject, 200),
        text,
        write(values),
        status,
        me().id(),
        ts(clock.instant()));
  }

  Map<String, String> systemValues(
      LeadDocumentsPort.LeadContext lead, String reference, String link) {
    long d = lead.dealershipId();
    IdentityPort.CurrentUser me = me();
    Map<String, String> v = new LinkedHashMap<>();
    v.put("customer.firstName", nz(lead.customerFirstName(), lead.customerFullName()));
    v.put("customer.fullName", lead.customerFullName());
    v.put("customer.email", lead.customerEmail());
    v.put("dealership.name", dealershipName(d));
    v.put("dealership.phone", null);
    v.put("site.name", lead.siteId() == null ? null : identity.siteNames(d).get(lead.siteId()));
    v.put("salesperson.name", myName());
    v.put("salesperson.email", identity.emailOf(me.id(), d).orElse(null));
    v.put("document.link", link);
    v.put("document.reference", reference);
    v.put("today", TODAY.format(clock.instant().atZone(LONDON)));
    v.put("vehicle.description", lead.vehicleDescription());
    v.put("vehicle.registration", lead.vehicleRegistration());
    return v;
  }

  private String linkUrl(String token) {
    return linkUrl("d", token);
  }

  /** The customer page for a token: {@code /d/} opens a document, {@code /u/} an upload request. */
  String linkUrl(String page, String token) {
    String base = properties.app() == null ? null : properties.app().baseUrl();
    String root = base == null || base.isBlank() ? "http://localhost:8080" : base.strip();
    if (root.endsWith("/")) {
      root = root.substring(0, root.length() - 1);
    }
    return root + "/" + page + "/" + URLEncoder.encode(token, StandardCharsets.UTF_8);
  }

  // ---------------------------------------------------------------- views

  /**
   * A short prefix a customer can read out on the phone: the starter documents have their own, any
   * other template its code cut to fit the reference column.
   */
  static String referencePrefix(String code) {
    return switch (code) {
      case "RESERVATION_CONFIRMATION" -> "RES";
      case "DEPOSIT_RECEIPT" -> "DEP";
      case "COLLECTION_CONFIRMATION" -> "COL";
      case "FINAL_INVOICE" -> "INV";
      default -> code.length() <= 20 ? code : code.substring(0, 20);
    };
  }

  /**
   * The staff fields are complete and valid; the error names the first field that is not (TPL-R-5).
   */
  private static TemplateEngine.Checked checkFields(TemplateRow t, Map<String, String> values) {
    TemplateEngine.Checked checked = TemplateEngine.check(t.fields(), values);
    if (!checked.complete()) {
      TemplateDtos.Problem p = checked.problems().get(0);
      String label =
          t.fields().stream()
              .filter(f -> f.key().equals(p.field()))
              .map(Field::label)
              .findFirst()
              .orElse(null);
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, label == null ? p.message() : label + ": " + p.message());
    }
    return checked;
  }

  /** Document templates that are issued by hand from the lead: every active one but the IDD. */
  private List<CustomerDocumentDtos.DocumentOption> documentOptions(long d) {
    return jdbc.query(
        """
        SELECT t.code, t.name, t.unavailable_reason, v.fields::text AS fields,
               v.acknowledgement_required, v.signature_required
          FROM document_templates t
          JOIN document_template_versions v ON v.template_id = t.id
         WHERE t.dealership_id = ? AND t.kind = 'DOCUMENT' AND t.is_active AND t.code <> ?
           AND v.version_no = (SELECT max(version_no) FROM document_template_versions
                                WHERE template_id = t.id)
         ORDER BY t.name
        """,
        (rs, i) ->
            new CustomerDocumentDtos.DocumentOption(
                rs.getString("code"),
                rs.getString("name"),
                readFields(rs.getString("fields")),
                rs.getBoolean("acknowledgement_required"),
                rs.getBoolean("signature_required"),
                rs.getString("unavailable_reason")),
        d,
        IDD);
  }

  private List<CustomerDocumentDtos.MessageOption> messageOptions(long d) {
    List<CustomerDocumentDtos.MessageOption> out = new ArrayList<>();
    jdbc.query(
        """
        SELECT t.code, t.name, v.subject, v.fields::text AS fields
          FROM document_templates t
          JOIN document_template_versions v ON v.template_id = t.id
         WHERE t.dealership_id = ? AND t.kind = 'MESSAGE' AND t.is_active
           AND t.unavailable_reason IS NULL
           AND v.version_no = (SELECT max(version_no) FROM document_template_versions
                                WHERE template_id = t.id)
         ORDER BY t.name
        """,
        rs -> {
          if (!NOT_SENT_BY_HAND.contains(rs.getString("code"))) {
            out.add(
                new CustomerDocumentDtos.MessageOption(
                    rs.getString("code"),
                    rs.getString("name"),
                    rs.getString("subject"),
                    readFields(rs.getString("fields"))));
          }
        },
        d);
    return out;
  }

  List<Document> documents(long d, long customerId) {
    List<Object[]> raw = new ArrayList<>();
    Set<Long> people = new HashSet<>();
    jdbc.query(
        """
        SELECT g.*, a.kind AS a_kind, a.acknowledged_at AS a_at, host(a.ip_address) AS a_ip,
               a.user_agent AS a_ua, a.template_version_no AS a_version, a.body_sha256 AS a_hash,
               a.consent_text AS a_consent, a.signer_name AS a_signer,
               a.signature_strokes::text AS a_strokes
          FROM generated_documents g
          LEFT JOIN document_acknowledgements a ON a.generated_document_id = g.id
         WHERE g.dealership_id = ? AND g.customer_id = ?
         ORDER BY g.created_at DESC, g.id DESC
        """,
        rs -> {
          people.add(rs.getLong("issued_by"));
          Evidence evidence =
              rs.getString("a_kind") == null
                  ? null
                  : new Evidence(
                      rs.getString("a_kind"),
                      instant(rs, "a_at"),
                      rs.getString("a_ip"),
                      rs.getString("a_ua"),
                      rs.getInt("a_version"),
                      rs.getString("a_hash"),
                      rs.getString("a_consent"),
                      rs.getString("a_signer"),
                      readStrokes(rs.getString("a_strokes")));
          raw.add(
              new Object[] {
                rs.getLong("id"),
                rs.getString("public_id"),
                rs.getString("reference"),
                rs.getString("template_code"),
                rs.getString("title"),
                effectiveStatus(rs.getString("status"), instant(rs, "expires_at")),
                rs.getInt("template_version_no"),
                rs.getBoolean("acknowledgement_required"),
                rs.getBoolean("signature_required"),
                instant(rs, "created_at"),
                instant(rs, "sent_at"),
                instant(rs, "first_viewed_at"),
                instant(rs, "completed_at"),
                instant(rs, "expires_at"),
                instant(rs, "cancelled_at"),
                rs.getString("cancel_reason"),
                rs.getLong("issued_by"),
                evidence
              });
        },
        d,
        customerId);
    Map<Long, List<Delivery>> byDocument = new HashMap<>();
    for (Object[] r : raw) {
      byDocument.put((Long) r[0], new ArrayList<>());
    }
    for (Map.Entry<Long, Delivery> e : deliveriesRaw(d, customerId, true)) {
      List<Delivery> list = byDocument.get(e.getKey());
      if (list != null) {
        list.add(e.getValue());
      }
    }
    Map<Long, String> names = names(people, d);
    List<Document> out = new ArrayList<>();
    for (Object[] r : raw) {
      out.add(
          new Document(
              (String) r[1],
              (String) r[2],
              (String) r[3],
              (String) r[4],
              (String) r[5],
              (Integer) r[6],
              (Boolean) r[7],
              (Boolean) r[8],
              (Instant) r[9],
              (Instant) r[10],
              (Instant) r[11],
              (Instant) r[12],
              (Instant) r[13],
              (Instant) r[14],
              (String) r[15],
              names.getOrDefault((Long) r[16], "A former colleague"),
              (Evidence) r[17],
              byDocument.get((Long) r[0])));
    }
    return out;
  }

  /** Messages sent from templates, without a document, newest first. */
  List<Delivery> messages(long d, long customerId) {
    return deliveriesRaw(d, customerId, false).stream().map(Map.Entry::getValue).toList();
  }

  /**
   * Deliveries of the customer, paired with their document id ({@code doc}) or with their own id
   * (template messages). An email's status comes from the lead conversation that sent it.
   */
  private List<Map.Entry<Long, Delivery>> deliveriesRaw(long d, long customerId, boolean doc) {
    List<Object[]> raw = new ArrayList<>();
    Set<Long> people = new HashSet<>();
    Set<Long> messageIds = new HashSet<>();
    jdbc.query(
        "SELECT * FROM document_deliveries WHERE dealership_id = ? AND customer_id = ? AND "
            + (doc ? "generated_document_id IS NOT NULL" : "generated_document_id IS NULL")
            + " ORDER BY sent_at DESC, id DESC",
        rs -> {
          people.add(rs.getLong("sent_by"));
          Long message =
              rs.getObject("lead_message_id") == null ? null : rs.getLong("lead_message_id");
          if (message != null) {
            messageIds.add(message);
          }
          raw.add(
              new Object[] {
                doc ? rs.getLong("generated_document_id") : rs.getLong("id"),
                rs.getString("channel"),
                rs.getString("template_code"),
                rs.getString("recipient"),
                rs.getString("subject"),
                rs.getString("status"),
                rs.getString("failure"),
                instant(rs, "sent_at"),
                rs.getLong("sent_by"),
                message
              });
        },
        d,
        customerId);
    Map<Long, LeadDocumentsPort.EmailOutcome> outcomes = crmOutcomes(messageIds);
    Map<Long, String> names = names(people, d);
    List<Map.Entry<Long, Delivery>> out = new ArrayList<>();
    for (Object[] r : raw) {
      String status = (String) r[5];
      String failure = (String) r[6];
      LeadDocumentsPort.EmailOutcome outcome = r[9] == null ? null : outcomes.get((Long) r[9]);
      if ("QUEUED".equals(status) && outcome != null) {
        status = outcome.status();
        failure = outcome.failure();
      }
      out.add(
          Map.entry(
              (Long) r[0],
              new Delivery(
                  (String) r[1],
                  (String) r[2],
                  (String) r[3],
                  (String) r[4],
                  status,
                  failure,
                  (Instant) r[7],
                  names.getOrDefault((Long) r[8], "A former colleague"))));
    }
    return out;
  }

  private Map<Long, LeadDocumentsPort.EmailOutcome> crmOutcomes(Collection<Long> ids) {
    return ids.isEmpty() ? Map.of() : crm.emailOutcomes(ids);
  }

  private Optional<IssuedRow> latestIdd(long d, long customerId) {
    return jdbc
        .query(
            "SELECT * FROM generated_documents WHERE dealership_id = ? AND customer_id = ?"
                + " AND template_code = ? AND status <> 'CANCELLED'"
                + " ORDER BY created_at DESC, id DESC LIMIT 1",
            (rs, i) -> issued(rs),
            d,
            customerId,
            IDD)
        .stream()
        .findFirst();
  }

  private Optional<IssuedRow> issuedRow(long d, long id) {
    return jdbc
        .query(
            "SELECT * FROM generated_documents WHERE dealership_id = ? AND id = ?",
            (rs, i) -> issued(rs),
            d,
            id)
        .stream()
        .findFirst();
  }

  record IssuedRow(
      long id,
      UUID publicId,
      String reference,
      String status,
      long templateVersionId,
      Instant expiresAt,
      Instant completedAt) {}

  private static IssuedRow issued(ResultSet rs) throws SQLException {
    return new IssuedRow(
        rs.getLong("id"),
        UUID.fromString(rs.getString("public_id")),
        rs.getString("reference"),
        rs.getString("status"),
        rs.getLong("template_version_id"),
        instant(rs, "expires_at"),
        instant(rs, "completed_at"));
  }

  // ---------------------------------------------------------------- templates

  record TemplateRow(
      long templateId,
      long versionId,
      String code,
      String name,
      String kind,
      boolean active,
      String unavailableReason,
      int versionNo,
      String subject,
      String body,
      List<Field> fields,
      boolean acknowledgementRequired,
      boolean signatureRequired,
      String consentText,
      Integer linkValidDays) {}

  TemplateRow currentTemplate(long d, String code) {
    List<TemplateRow> rows =
        jdbc.query(
            """
            SELECT t.id AS template_id, v.id AS version_id, t.code, t.name, t.kind, t.is_active,
                   t.unavailable_reason, v.version_no, v.subject, v.body, v.fields::text AS fields,
                   v.acknowledgement_required, v.signature_required, v.consent_text,
                   v.link_valid_days
              FROM document_templates t
              JOIN document_template_versions v ON v.template_id = t.id
             WHERE t.dealership_id = ? AND t.code = ?
             ORDER BY v.version_no DESC
             LIMIT 1
            """,
            (rs, i) -> {
              int days = rs.getInt("link_valid_days");
              Integer linkDays = rs.wasNull() ? null : days;
              return new TemplateRow(
                  rs.getLong("template_id"),
                  rs.getLong("version_id"),
                  rs.getString("code"),
                  rs.getString("name"),
                  rs.getString("kind"),
                  rs.getBoolean("is_active"),
                  rs.getString("unavailable_reason"),
                  rs.getInt("version_no"),
                  rs.getString("subject"),
                  rs.getString("body"),
                  readFields(rs.getString("fields")),
                  rs.getBoolean("acknowledgement_required"),
                  rs.getBoolean("signature_required"),
                  rs.getString("consent_text"),
                  linkDays);
            },
            d,
            code);
    if (rows.isEmpty()) {
      throw new DomainException(ErrorCode.NOT_FOUND, "Template not found");
    }
    return rows.get(0);
  }

  private static void requireUsable(TemplateRow t, String kind) {
    if (!kind.equals(t.kind())) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "That template cannot be sent here");
    }
    if (t.unavailableReason() != null) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, t.unavailableReason());
    }
    if (!t.active()) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED,
          "The " + t.name() + " template is switched off in Document templates");
    }
  }

  // ---------------------------------------------------------------- helpers

  IdentityPort.CurrentUser me() {
    return identity.currentUser().orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED));
  }

  String myName() {
    IdentityPort.CurrentUser me = me();
    return (nz(me.firstName(), "") + " " + nz(me.lastName(), "")).strip();
  }

  private String senderAddress() {
    IdentityPort.CurrentUser me = me();
    return identity
        .emailOf(me.id(), me.dealershipId())
        .orElseThrow(
            () ->
                new DomainException(
                    ErrorCode.VALIDATION_FAILED,
                    "Add your email address in My profile before sending email"));
  }

  private Map<Long, String> names(Set<Long> ids, long d) {
    return ids.isEmpty() ? Map.of() : identity.displayNames(ids, d);
  }

  private List<Field> readFields(String text) {
    try {
      return json.readValue(text, FIELD_LIST);
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("stored template fields are unreadable", ex);
    }
  }

  String write(Object value) {
    try {
      return json.writeValueAsString(value);
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("value could not be written", ex);
    }
  }

  static Instant instant(ResultSet rs, String column) throws SQLException {
    Timestamp t = rs.getTimestamp(column);
    return t == null ? null : t.toInstant();
  }

  static Timestamp ts(Instant i) {
    return i == null ? null : Timestamp.from(i);
  }

  static UUID uuid(String s) {
    try {
      return UUID.fromString(s);
    } catch (IllegalArgumentException | NullPointerException ex) {
      throw new DomainException(ErrorCode.NOT_FOUND, "Document not found");
    }
  }

  static boolean notBlank(String s) {
    return s != null && !s.isBlank();
  }

  private static String nz(String s, String fallback) {
    return s == null || s.isBlank() ? fallback : s;
  }

  private static String truncate(String s, int max) {
    return s == null || s.length() <= max ? s : s.substring(0, max);
  }
}
