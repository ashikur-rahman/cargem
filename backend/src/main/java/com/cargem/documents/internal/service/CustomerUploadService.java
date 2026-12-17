package com.cargem.documents.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.crm.api.LeadDocumentsPort;
import com.cargem.documents.api.CustomerUploadDtos;
import com.cargem.documents.api.CustomerUploadDtos.CustomerFile;
import com.cargem.documents.api.CustomerUploadDtos.DocumentRequest;
import com.cargem.documents.api.CustomerUploadDtos.RequestItem;
import com.cargem.documents.api.CustomerUploadDtos.RequestType;
import com.cargem.identity.api.IdentityPort;
import com.cargem.identity.api.Permissions;
import com.cargem.platform.api.FileStorage;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.io.InputStream;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Document requests and customer uploads (M-CUSTOMER-DOCUMENTS §7, ADR-124). Staff ask a lead's
 * customer for documents and send an upload link; the customer uploads against each requested type
 * without logging in; staff with {@code documents.verify} open, accept, reject or re-classify each
 * file. Uploaded files are restricted: listing and opening needs {@code
 * documents.view_customer_files}, a salesperson only for customers on their own leads, and every
 * open is audited (UPL-R-8, UPL-R-9).
 */
@Service
public class CustomerUploadService {

  /** UPL-R-2: at most ten files on one request. */
  static final int MAX_FILES_PER_REQUEST = 10;

  /** How long an upload link works. */
  static final Duration LINK_VALIDITY = Duration.ofDays(14);

  /** The seeded types (UPL-R-1); a dealership may add more later. */
  private static final List<String[]> STARTER_TYPES =
      List.of(
          new String[] {"DRIVING_LICENCE_FRONT", "Driving licence (front)"},
          new String[] {"DRIVING_LICENCE_BACK", "Driving licence (back)"},
          new String[] {"PROOF_OF_ADDRESS", "Proof of address"},
          new String[] {"OTHER", "Other document"});

  /** The customer sees the reason, never the internal note (UPL-R-6). */
  static final Map<String, String> REJECT_REASONS =
      Map.of(
          "UNREADABLE", "The document could not be read",
          "EXPIRED", "The document has expired",
          "WRONG_DOCUMENT", "This is not the document we asked for",
          "NAME_MISMATCH", "The name does not match",
          "ADDRESS_MISMATCH", "The address does not match",
          "OTHER", "Please send it again");

  private final JdbcTemplate jdbc;
  private final IdentityPort identity;
  private final AuditPort audit;
  private final LeadDocumentsPort crm;
  private final CustomerDocumentService documents;
  private final DocumentTemplateService templates;
  private final FileStorage storage;
  private final Clock clock;

  public CustomerUploadService(
      JdbcTemplate jdbc,
      IdentityPort identity,
      AuditPort audit,
      LeadDocumentsPort crm,
      CustomerDocumentService documents,
      DocumentTemplateService templates,
      FileStorage storage,
      Clock clock) {
    this.jdbc = jdbc;
    this.identity = identity;
    this.audit = audit;
    this.crm = crm;
    this.documents = documents;
    this.templates = templates;
    this.storage = storage;
    this.clock = clock;
  }

  // ---------------------------------------------------------------- request (EP-DOC-023)

  @Transactional
  public CustomerUploadDtos.RequestIssued request(
      String customerPublicId, CustomerUploadDtos.RequestDocuments body) {
    LeadDocumentsPort.LeadContext lead = crm.requireVisibleLead(body.leadPublicId());
    long d = lead.dealershipId();
    if (lead.customerPublicId() == null || !lead.customerPublicId().equals(customerPublicId)) {
      throw new DomainException(ErrorCode.NOT_FOUND, "Customer not found");
    }
    String channel = body.channel();
    String from = documents.requireReachable(lead, channel);
    ensureTypes(d);
    templates.ensureSeeded(d);
    Map<String, Long> typeIds = new LinkedHashMap<>();
    Map<String, String> labels = new LinkedHashMap<>();
    for (String code : new java.util.LinkedHashSet<>(body.types())) {
      List<Map<String, Object>> t =
          jdbc.queryForList(
              "SELECT id, label FROM document_request_types WHERE dealership_id = ? AND code = ?"
                  + " AND is_active",
              d,
              code);
      if (t.isEmpty()) {
        throw new DomainException(ErrorCode.VALIDATION_FAILED, "Unknown document type: " + code);
      }
      typeIds.put(code, ((Number) t.get(0).get("id")).longValue());
      labels.put(code, (String) t.get(0).get("label"));
    }
    Instant now = clock.instant();
    long me = documents.me().id();
    String message = body.message() == null || body.message().isBlank() ? null : body.message();
    Long requestId =
        jdbc.queryForObject(
            "INSERT INTO document_requests (dealership_id, customer_id, lead_id, message,"
                + " created_by, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING id",
            Long.class,
            d,
            lead.customerId(),
            lead.leadId(),
            message == null ? null : message.strip(),
            me,
            CustomerDocumentService.ts(now),
            CustomerDocumentService.ts(now));
    for (long typeId : typeIds.values()) {
      jdbc.update(
          "INSERT INTO document_request_items (dealership_id, request_id, type_id, updated_at)"
              + " VALUES (?, ?, ?, ?)",
          d,
          requestId,
          typeId,
          CustomerDocumentService.ts(now));
    }

    String token = CustomerLinks.newToken();
    Instant expires = now.plus(LINK_VALIDITY);
    Long linkId =
        jdbc.queryForObject(
            "INSERT INTO customer_links (dealership_id, token_hash, purpose, document_request_id,"
                + " expires_at, created_by, created_at) VALUES (?, ?, 'UPLOAD', ?, ?, ?, ?)"
                + " RETURNING id",
            Long.class,
            d,
            CustomerLinks.hash(token),
            requestId,
            CustomerDocumentService.ts(expires),
            me,
            CustomerDocumentService.ts(now));
    String url = documents.linkUrl("u", token);

    CustomerDocumentService.TemplateRow t =
        documents.currentTemplate(d, StarterCatalogue.DOCUMENT_REQUEST);
    String list =
        labels.values().stream().map(l -> "- " + l).collect(Collectors.joining("\n"))
            + (message == null ? "" : "\n\n" + message.strip());
    Map<String, String> values = Map.of("requestedDocuments", list);
    TemplateEngine.Resolved r =
        TemplateEngine.resolver(documents.systemValues(lead, null, url), t.fields(), values, false);
    String subject = TemplateEngine.renderLine(t.subject(), r);
    String text = TemplateEngine.renderText(t.body(), r);
    String recorded =
        TemplateEngine.renderText(
            t.body(),
            TemplateEngine.resolver(
                documents.systemValues(lead, null, "[secure link]"), t.fields(), values, false));
    String link = null;
    String whatsapp = null;
    if ("EMAIL".equals(channel)) {
      long messageId =
          crm.queueEmail(
              lead.leadPublicId(),
              from,
              documents.myName(),
              lead.customerEmail(),
              subject,
              text,
              TemplateEngine.renderHtml(t.body(), r),
              recorded);
      documents.recordDelivery(
          d,
          null,
          linkId,
          messageId,
          lead,
          t,
          "EMAIL",
          lead.customerEmail(),
          subject,
          recorded,
          values,
          "QUEUED");
    } else {
      link = url;
      whatsapp = "WHATSAPP".equals(channel) ? text : null;
      documents.recordDelivery(
          d,
          null,
          linkId,
          null,
          lead,
          t,
          "WHATSAPP".equals(channel) ? "WHATSAPP_CLICK" : "LINK_COPIED",
          "WHATSAPP".equals(channel) ? lead.customerMobile() : null,
          null,
          null,
          values,
          "SHARED");
    }
    audit.record(
        AuditAction.DOCUMENT_REQUESTED,
        "DOCUMENT_REQUEST",
        requestId,
        null,
        null,
        Map.of("types", List.copyOf(typeIds.keySet()), "channel", channel, "linkId", linkId));
    DocumentRequest view =
        requests(d, lead.customerId()).stream()
            .filter(x -> x.publicId().equals(publicIdOf(requestId)))
            .findFirst()
            .orElseThrow();
    return new CustomerUploadDtos.RequestIssued(view, link, whatsapp);
  }

  private String publicIdOf(long requestId) {
    return jdbc.queryForObject(
        "SELECT public_id::text FROM document_requests WHERE id = ?", String.class, requestId);
  }

  // ---------------------------------------------------------------- cancel (EP-DOC-030)

  @Transactional
  public DocumentRequest cancel(String requestPublicId, CustomerUploadDtos.CancelRequest body) {
    long d = documents.me().dealershipId();
    Map<String, Object> row = requestRow(d, requestPublicId, true);
    requireCustomerVisible(row);
    if (!"OPEN".equals(row.get("status"))) {
      throw new DomainException(
          ErrorCode.CANCELLATION_NOT_PERMITTED, "Only an open request can be cancelled");
    }
    long id = ((Number) row.get("id")).longValue();
    Instant now = clock.instant();
    jdbc.update(
        "UPDATE document_requests SET status = 'CANCELLED', version = version + 1, updated_at = ?"
            + " WHERE id = ?",
        CustomerDocumentService.ts(now),
        id);
    jdbc.update(
        "UPDATE document_request_items SET status = 'CANCELLED', version = version + 1,"
            + " updated_at = ? WHERE request_id = ? AND status IN ('REQUESTED', 'REJECTED')",
        CustomerDocumentService.ts(now),
        id);
    jdbc.update(
        "UPDATE customer_links SET revoked_at = ?, revoked_reason = 'CANCELLED'"
            + " WHERE document_request_id = ? AND revoked_at IS NULL",
        CustomerDocumentService.ts(now),
        id);
    audit.record(
        AuditAction.DOCUMENT_REQUEST_CANCELLED,
        "DOCUMENT_REQUEST",
        id,
        null,
        null,
        Map.of("reason", true));
    long customer = ((Number) row.get("customer_id")).longValue();
    return requests(d, customer).stream()
        .filter(r -> r.publicId().equals(row.get("public_id").toString()))
        .findFirst()
        .orElseThrow();
  }

  // ---------------------------------------------------------------- staff view (EP-DOC-029)

  @Transactional
  public CustomerUploadDtos.Uploads forCustomer(String customerPublicId) {
    long d = documents.me().dealershipId();
    LeadDocumentsPort.CustomerRef c =
        crm.customer(customerPublicId)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Customer not found"));
    ensureTypes(d);
    boolean mayView = mayViewFiles(c.customerId());
    return new CustomerUploadDtos.Uploads(
        c.customerPublicId(),
        requests(d, c.customerId()),
        mayView ? files(d, c.customerId()) : null,
        !mayView,
        holds(Permissions.DOCUMENTS_VERIFY),
        types(d));
  }

  // ---------------------------------------------------------------- open a file (EP-FILE-005)

  /** What the download endpoint streams. */
  public record Download(String fileName, String mimeType, long sizeBytes, InputStream content) {}

  /**
   * Opens an uploaded customer file. The first open by a reviewer moves it to {@code UNDER_REVIEW}
   * (UPL-R-5); every open is audited (UPL-R-9).
   */
  @Transactional
  public Download open(String filePublicId) {
    long d = documents.me().dealershipId();
    UUID id = CustomerDocumentService.uuid(filePublicId);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT cf.id, cf.customer_id, cf.status, cf.request_item_id, cf.file_id"
                + " FROM customer_files cf JOIN stored_files sf ON sf.id = cf.file_id"
                + " WHERE sf.public_id = ? AND cf.dealership_id = ? AND sf.deleted_at IS NULL"
                + " FOR UPDATE OF cf",
            id,
            d);
    if (rows.isEmpty()) {
      throw new DomainException(ErrorCode.NOT_FOUND, "File not found");
    }
    Map<String, Object> row = rows.get(0);
    long customer = ((Number) row.get("customer_id")).longValue();
    if (!holds(Permissions.DOCUMENTS_VIEW_CUSTOMER_FILES) || !mayViewFiles(customer)) {
      throw new DomainException(ErrorCode.NOT_FOUND, "File not found");
    }
    long fileRow = ((Number) row.get("id")).longValue();
    if ("UPLOADED".equals(row.get("status")) && holds(Permissions.DOCUMENTS_VERIFY)) {
      Instant now = clock.instant();
      jdbc.update(
          "UPDATE customer_files SET status = 'UNDER_REVIEW', version = version + 1,"
              + " updated_at = ? WHERE id = ?",
          CustomerDocumentService.ts(now),
          fileRow);
      if (row.get("request_item_id") != null) {
        jdbc.update(
            "UPDATE document_request_items SET status = 'UNDER_REVIEW', version = version + 1,"
                + " updated_at = ? WHERE id = ? AND status = 'UPLOADED'",
            CustomerDocumentService.ts(now),
            row.get("request_item_id"));
      }
    }
    audit.record(
        AuditAction.CUSTOMER_FILE_VIEWED,
        "CUSTOMER_FILE",
        fileRow,
        null,
        null,
        Map.of("customerId", customer));
    long storedId = ((Number) row.get("file_id")).longValue();
    FileStorage.Stored stored =
        storage
            .find(storedId)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "File not found"));
    return new Download(
        stored.originalFilename(),
        stored.mimeDetected(),
        stored.sizeBytes(),
        storage.open(storedId));
  }

  // ---------------------------------------------------------------- review (EP-DOC-026)

  @Transactional
  public CustomerFile review(String customerFilePublicId, CustomerUploadDtos.Review body) {
    long d = documents.me().dealershipId();
    UUID id = CustomerDocumentService.uuid(customerFilePublicId);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT id, customer_id, status, request_item_id, version FROM customer_files"
                + " WHERE public_id = ? AND dealership_id = ? FOR UPDATE",
            id,
            d);
    if (rows.isEmpty()) {
      throw new DomainException(ErrorCode.NOT_FOUND, "File not found");
    }
    Map<String, Object> row = rows.get(0);
    long customer = ((Number) row.get("customer_id")).longValue();
    if (!mayViewFiles(customer)) {
      throw new DomainException(ErrorCode.NOT_FOUND, "File not found");
    }
    if (((Number) row.get("version")).longValue() != body.version()) {
      throw new DomainException(ErrorCode.VERSION_CONFLICT);
    }
    long fileRow = ((Number) row.get("id")).longValue();
    Object item = row.get("request_item_id");
    String status = (String) row.get("status");
    Instant now = clock.instant();
    long me = documents.me().id();
    Map<String, Object> details = new LinkedHashMap<>();
    details.put("action", body.action());
    switch (body.action()) {
      case "ACCEPT" -> {
        if (!"UNDER_REVIEW".equals(status)) {
          throw new DomainException(
              ErrorCode.VALIDATION_FAILED,
              "UPLOADED".equals(status)
                  ? "Open the file and check it before accepting it"
                  : "This file has already been reviewed");
        }
        jdbc.update(
            "UPDATE customer_files SET status = 'ACCEPTED', reviewed_by = ?, reviewed_at = ?,"
                + " version = version + 1, updated_at = ? WHERE id = ?",
            me,
            CustomerDocumentService.ts(now),
            CustomerDocumentService.ts(now),
            fileRow);
        if (item != null) {
          jdbc.update(
              "UPDATE document_request_items SET status = 'ACCEPTED', version = version + 1,"
                  + " updated_at = ? WHERE id = ?",
              CustomerDocumentService.ts(now),
              item);
        }
      }
      case "REJECT" -> {
        if (!"UNDER_REVIEW".equals(status)) {
          throw new DomainException(
              ErrorCode.VALIDATION_FAILED,
              "UPLOADED".equals(status)
                  ? "Open the file and check it before rejecting it"
                  : "This file has already been reviewed");
        }
        if (body.reason() == null) {
          throw new DomainException(ErrorCode.REASON_REQUIRED, "Choose why it is rejected");
        }
        if ("OTHER".equals(body.reason()) && (body.note() == null || body.note().isBlank())) {
          throw new DomainException(ErrorCode.REASON_REQUIRED, "Add a note for Other");
        }
        jdbc.update(
            "UPDATE customer_files SET status = 'REJECTED', reject_reason = ?, reject_note = ?,"
                + " reviewed_by = ?, reviewed_at = ?, version = version + 1, updated_at = ?"
                + " WHERE id = ?",
            body.reason(),
            body.note() == null || body.note().isBlank() ? null : body.note().strip(),
            me,
            CustomerDocumentService.ts(now),
            CustomerDocumentService.ts(now),
            fileRow);
        if (item != null) {
          // The customer may send a replacement on the same link (UPL-R-6).
          jdbc.update(
              "UPDATE document_request_items SET status = 'REQUESTED', version = version + 1,"
                  + " updated_at = ? WHERE id = ?",
              CustomerDocumentService.ts(now),
              item);
          jdbc.update(
              "UPDATE document_requests SET status = 'OPEN', version = version + 1,"
                  + " updated_at = ? WHERE id = (SELECT request_id FROM document_request_items"
                  + " WHERE id = ?) AND status = 'COMPLETED'",
              CustomerDocumentService.ts(now),
              item);
        }
        details.put("reason", body.reason());
      }
      default -> {
        if (body.typeCode() == null) {
          throw new DomainException(ErrorCode.VALIDATION_FAILED, "Choose the document type");
        }
        Long type =
            jdbc
                .queryForList(
                    "SELECT id FROM document_request_types WHERE dealership_id = ? AND code = ?",
                    Long.class,
                    d,
                    body.typeCode())
                .stream()
                .findFirst()
                .orElseThrow(
                    () ->
                        new DomainException(ErrorCode.VALIDATION_FAILED, "Unknown document type"));
        jdbc.update(
            "UPDATE customer_files SET type_id = ?, version = version + 1, updated_at = ?"
                + " WHERE id = ?",
            type,
            CustomerDocumentService.ts(now),
            fileRow);
        details.put("type", body.typeCode());
      }
    }
    if (item != null) {
      completeIfDone(((Number) item).longValue(), now);
    }
    audit.record(AuditAction.CUSTOMER_FILE_REVIEWED, "CUSTOMER_FILE", fileRow, null, null, details);
    return files(d, customer).stream()
        .filter(f -> f.publicId().equals(id.toString()))
        .findFirst()
        .orElseThrow();
  }

  // ---------------------------------------------------------------- public (EP-DOC-024, 025)

  /** The upload link a token opens, if any. */
  public Optional<PublicDocumentService.LinkRef> find(String token) {
    if (!CustomerLinks.wellFormed(token)) {
      return Optional.empty();
    }
    return jdbc
        .query(
            "SELECT id, dealership_id FROM customer_links WHERE token_hash = ?"
                + " AND purpose = 'UPLOAD'",
            (rs, i) ->
                new PublicDocumentService.LinkRef(rs.getLong("id"), rs.getLong("dealership_id")),
            CustomerLinks.hash(token))
        .stream()
        .findFirst();
  }

  @Transactional
  public CustomerUploadDtos.PublicRequest view(PublicDocumentService.LinkRef link) {
    Map<String, Object> r = requireLive(link, false);
    Instant now = clock.instant();
    jdbc.update(
        "UPDATE customer_links SET use_count = use_count + 1,"
            + " first_used_at = COALESCE(first_used_at, ?), last_used_at = ? WHERE id = ?",
        CustomerDocumentService.ts(now),
        CustomerDocumentService.ts(now),
        link.id());
    return publicView(link, r);
  }

  /**
   * EP-DOC-025. One file against one requested item: checked by its bytes, images cleaned, stored
   * and filed on the customer, and the salesperson told through the lead's conversation.
   */
  @Transactional
  public CustomerUploadDtos.PublicRequest upload(
      PublicDocumentService.LinkRef link,
      String itemPublicId,
      byte[] content,
      String fileName,
      String declaredType,
      String ipAddress) {
    Map<String, Object> r = requireLive(link, true);
    long d = link.dealershipId();
    long requestId = ((Number) r.get("request_id")).longValue();
    if (!"OPEN".equals(r.get("status"))) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "Everything requested has been received. Thank you.");
    }
    UUID itemId;
    try {
      itemId = UUID.fromString(itemPublicId == null ? "" : itemPublicId);
    } catch (IllegalArgumentException ex) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "Choose which document this is");
    }
    List<Map<String, Object>> items =
        jdbc.queryForList(
            "SELECT i.id, i.type_id, i.status, t.label FROM document_request_items i"
                + " JOIN document_request_types t ON t.id = i.type_id"
                + " WHERE i.public_id = ? AND i.request_id = ? AND i.dealership_id = ?",
            itemId,
            requestId,
            d);
    if (items.isEmpty()) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "Choose which document this is");
    }
    Map<String, Object> item = items.get(0);
    String itemStatus = (String) item.get("status");
    if (!Set.of("REQUESTED", "UPLOADED").contains(itemStatus)) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED,
          "We already have this document. Contact the dealership if you need to change it.");
    }
    Long already =
        jdbc.queryForObject(
            "SELECT count(*) FROM customer_files cf JOIN document_request_items i"
                + " ON i.id = cf.request_item_id WHERE i.request_id = ?",
            Long.class,
            requestId);
    if (already != null && already >= MAX_FILES_PER_REQUEST) {
      throw new DomainException(
          ErrorCode.DOCUMENT_LIMIT_EXCEEDED,
          "You have sent the most files allowed on this link. Contact the dealership.");
    }
    FileStorage.Stored stored = storage.store(d, content, fileName, declaredType, null);
    long customer = ((Number) r.get("customer_id")).longValue();
    long itemRow = ((Number) item.get("id")).longValue();
    Instant now = clock.instant();
    Long fileRow =
        jdbc.queryForObject(
            "INSERT INTO customer_files (dealership_id, customer_id, request_item_id, type_id,"
                + " file_id, uploaded_via, uploader_ip, created_at, updated_at)"
                + " VALUES (?, ?, ?, ?, ?, 'CUSTOMER_LINK', ?::inet, ?, ?) RETURNING id",
            Long.class,
            d,
            customer,
            itemRow,
            item.get("type_id"),
            stored.id(),
            inetOrNull(ipAddress),
            CustomerDocumentService.ts(now),
            CustomerDocumentService.ts(now));
    jdbc.update(
        "UPDATE document_request_items SET status = 'UPLOADED', version = version + 1,"
            + " updated_at = ? WHERE id = ?",
        CustomerDocumentService.ts(now),
        itemRow);
    jdbc.update(
        "UPDATE customer_links SET last_used_at = ?, use_count = use_count + 1 WHERE id = ?",
        CustomerDocumentService.ts(now),
        link.id());
    audit.record(
        AuditAction.DOCUMENT_UPLOADED,
        "CUSTOMER_FILE",
        fileRow,
        null,
        null,
        Map.of(
            "linkId",
            link.id(),
            "requestId",
            requestId,
            "type",
            String.valueOf(item.get("label")),
            "mime",
            stored.mimeDetected(),
            "sizeBytes",
            stored.sizeBytes()));
    Object leadId = r.get("lead_id");
    if (leadId != null) {
      crm.customerActivityNote(
          d,
          ((Number) leadId).longValue(),
          "The customer uploaded " + item.get("label") + ". It is waiting to be checked.");
    }
    return publicView(link, requireLive(link, false));
  }

  // ---------------------------------------------------------------- internals

  /** Seeds the starter document types for a dealership on first use (UPL-R-1). */
  void ensureTypes(long d) {
    int order = 0;
    for (String[] t : STARTER_TYPES) {
      jdbc.update(
          "INSERT INTO document_request_types (dealership_id, code, label, sort_order)"
              + " VALUES (?, ?, ?, ?) ON CONFLICT (dealership_id, code) DO NOTHING",
          d,
          t[0],
          t[1],
          order++);
    }
  }

  private List<RequestType> types(long d) {
    return jdbc.query(
        "SELECT code, label FROM document_request_types WHERE dealership_id = ? AND is_active"
            + " ORDER BY sort_order, label",
        (rs, i) -> new RequestType(rs.getString("code"), rs.getString("label")),
        d);
  }

  private Map<String, Object> requestRow(long d, String publicId, boolean lock) {
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT r.id, r.public_id, r.customer_id, r.status, l.public_id::text AS lead_public_id"
                + " FROM document_requests r LEFT JOIN leads l ON l.id = r.lead_id"
                + " WHERE r.public_id = ? AND r.dealership_id = ?"
                + (lock ? " FOR UPDATE OF r" : ""),
            CustomerDocumentService.uuid(publicId),
            d);
    if (rows.isEmpty()) {
      throw new DomainException(ErrorCode.NOT_FOUND, "Request not found");
    }
    return rows.get(0);
  }

  private void requireCustomerVisible(Map<String, Object> row) {
    if (row.get("lead_public_id") != null) {
      crm.requireVisibleLead((String) row.get("lead_public_id"));
    } else if (!crm.customerOnVisibleLead(((Number) row.get("customer_id")).longValue())) {
      throw new DomainException(ErrorCode.NOT_FOUND, "Request not found");
    }
  }

  /**
   * UPL-R-8, OD-CDOC-4: the capability, and for anyone who neither verifies nor sees every lead,
   * the customer must be on one of their own leads.
   */
  private boolean mayViewFiles(long customerId) {
    if (!holds(Permissions.DOCUMENTS_VIEW_CUSTOMER_FILES)) {
      return false;
    }
    return holds(Permissions.DOCUMENTS_VERIFY) || crm.customerOnVisibleLead(customerId);
  }

  private boolean holds(String permission) {
    return identity.currentUser().map(u -> u.permissions().contains(permission)).orElse(false);
  }

  /** A request whose every item is accepted or cancelled is complete (UPL-R-7). */
  private void completeIfDone(long itemId, Instant now) {
    jdbc.update(
        "UPDATE document_requests r SET status = 'COMPLETED', version = version + 1,"
            + " updated_at = ? WHERE r.id = (SELECT request_id FROM document_request_items"
            + " WHERE id = ?) AND r.status = 'OPEN' AND NOT EXISTS (SELECT 1 FROM"
            + " document_request_items i WHERE i.request_id = r.id"
            + " AND i.status NOT IN ('ACCEPTED', 'CANCELLED'))",
        CustomerDocumentService.ts(now),
        itemId);
  }

  List<DocumentRequest> requests(long d, long customerId) {
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            """
            SELECT r.id, r.public_id::text AS public_id, r.status, r.message, r.created_at,
                   r.created_by,
                   (SELECT max(expires_at) FROM customer_links k
                     WHERE k.document_request_id = r.id AND k.revoked_at IS NULL) AS expires_at
              FROM document_requests r
             WHERE r.dealership_id = ? AND r.customer_id = ?
             ORDER BY r.created_at DESC, r.id DESC
            """,
            d,
            customerId);
    if (rows.isEmpty()) {
      return List.of();
    }
    Set<Long> people = new HashSet<>();
    rows.forEach(r -> people.add(((Number) r.get("created_by")).longValue()));
    Map<Long, String> names = identity.displayNames(people, d);
    List<Long> ids = rows.stream().map(r -> ((Number) r.get("id")).longValue()).toList();
    Map<Long, List<RequestItem>> items = new LinkedHashMap<>();
    jdbc.query(
        "SELECT i.request_id, i.public_id::text AS public_id, t.code, t.label, i.status,"
            + " (SELECT count(*) FROM customer_files cf WHERE cf.request_item_id = i.id) AS files"
            + " FROM document_request_items i JOIN document_request_types t ON t.id = i.type_id"
            + " WHERE i.dealership_id = ? AND i.request_id = ANY (?) ORDER BY t.sort_order, i.id",
        rs -> {
          items
              .computeIfAbsent(rs.getLong("request_id"), k -> new ArrayList<>())
              .add(
                  new RequestItem(
                      rs.getString("public_id"),
                      rs.getString("code"),
                      rs.getString("label"),
                      rs.getString("status"),
                      rs.getInt("files")));
        },
        d,
        ids.toArray(Long[]::new));
    List<DocumentRequest> out = new ArrayList<>();
    for (Map<String, Object> r : rows) {
      long id = ((Number) r.get("id")).longValue();
      out.add(
          new DocumentRequest(
              (String) r.get("public_id"),
              (String) r.get("status"),
              (String) r.get("message"),
              toInstant(r.get("created_at")),
              names.getOrDefault(((Number) r.get("created_by")).longValue(), "A member of staff"),
              toInstant(r.get("expires_at")),
              items.getOrDefault(id, List.of())));
    }
    return out;
  }

  List<CustomerFile> files(long d, long customerId) {
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            """
            SELECT cf.public_id::text AS public_id, sf.public_id::text AS file_public_id,
                   t.code, t.label, cf.status, sf.original_filename, sf.mime_detected,
                   sf.size_bytes, cf.uploaded_via, cf.created_at, cf.reviewed_by, cf.reviewed_at,
                   cf.reject_reason, cf.reject_note, cf.version
              FROM customer_files cf
              JOIN stored_files sf ON sf.id = cf.file_id
              JOIN document_request_types t ON t.id = cf.type_id
             WHERE cf.dealership_id = ? AND cf.customer_id = ? AND sf.deleted_at IS NULL
             ORDER BY cf.created_at DESC, cf.id DESC
            """,
            d,
            customerId);
    Set<Long> people = new HashSet<>();
    rows.forEach(
        r -> {
          if (r.get("reviewed_by") != null) {
            people.add(((Number) r.get("reviewed_by")).longValue());
          }
        });
    Map<Long, String> names = people.isEmpty() ? Map.of() : identity.displayNames(people, d);
    List<CustomerFile> out = new ArrayList<>();
    for (Map<String, Object> r : rows) {
      out.add(
          new CustomerFile(
              (String) r.get("public_id"),
              (String) r.get("file_public_id"),
              (String) r.get("code"),
              (String) r.get("label"),
              (String) r.get("status"),
              (String) r.get("original_filename"),
              (String) r.get("mime_detected"),
              ((Number) r.get("size_bytes")).longValue(),
              (String) r.get("uploaded_via"),
              toInstant(r.get("created_at")),
              r.get("reviewed_by") == null
                  ? null
                  : names.get(((Number) r.get("reviewed_by")).longValue()),
              toInstant(r.get("reviewed_at")),
              (String) r.get("reject_reason"),
              (String) r.get("reject_note"),
              ((Number) r.get("version")).longValue()));
    }
    return out;
  }

  /** The file a customer file row stores, for the download path. */
  String storedPublicId(String customerFilePublicId) {
    return jdbc
        .queryForList(
            "SELECT sf.public_id::text FROM customer_files cf JOIN stored_files sf"
                + " ON sf.id = cf.file_id WHERE cf.public_id = ?",
            String.class,
            CustomerDocumentService.uuid(customerFilePublicId))
        .stream()
        .findFirst()
        .orElse(null);
  }

  private Map<String, Object> requireLive(PublicDocumentService.LinkRef link, boolean lock) {
    List<Map<String, Object>> found =
        jdbc.queryForList(
            "SELECT l.revoked_at, l.expires_at AS link_expires, r.id AS request_id,"
                + " r.customer_id, r.lead_id, r.status, r.message"
                + " FROM customer_links l JOIN document_requests r"
                + " ON r.id = l.document_request_id AND r.dealership_id = l.dealership_id"
                + " WHERE l.id = ? AND l.dealership_id = ?"
                + (lock ? " FOR UPDATE OF r" : ""),
            link.id(),
            link.dealershipId());
    if (found.isEmpty()) {
      throw invalid();
    }
    Map<String, Object> r = found.get(0);
    Instant expires = toInstant(r.get("link_expires"));
    if (r.get("revoked_at") != null
        || expires == null
        || expires.isBefore(clock.instant())
        || "CANCELLED".equals(r.get("status"))) {
      throw invalid();
    }
    return r;
  }

  private CustomerUploadDtos.PublicRequest publicView(
      PublicDocumentService.LinkRef link, Map<String, Object> r) {
    long requestId = ((Number) r.get("request_id")).longValue();
    List<CustomerUploadDtos.PublicItem> items =
        jdbc.query(
            """
            SELECT i.public_id::text AS public_id, t.label, i.status,
                   (SELECT count(*) FROM customer_files cf WHERE cf.request_item_id = i.id) AS files,
                   (SELECT cf.reject_reason FROM customer_files cf
                     WHERE cf.request_item_id = i.id AND cf.status = 'REJECTED'
                     ORDER BY cf.reviewed_at DESC LIMIT 1) AS reason
              FROM document_request_items i JOIN document_request_types t ON t.id = i.type_id
             WHERE i.request_id = ? AND i.status <> 'CANCELLED'
             ORDER BY t.sort_order, i.id
            """,
            (rs, i) -> {
              String status = rs.getString("status");
              String reason = rs.getString("reason");
              return new CustomerUploadDtos.PublicItem(
                  rs.getString("public_id"),
                  rs.getString("label"),
                  // The customer sees received, accepted or "send again" — never internal review
                  // steps.
                  switch (status) {
                    case "ACCEPTED" -> "ACCEPTED";
                    case "UPLOADED", "UNDER_REVIEW" -> "RECEIVED";
                    default -> reason != null ? "SEND_AGAIN" : "NEEDED";
                  },
                  rs.getInt("files"),
                  "REQUESTED".equals(status) && reason != null ? REJECT_REASONS.get(reason) : null);
            },
            requestId);
    Long used =
        jdbc.queryForObject(
            "SELECT count(*) FROM customer_files cf JOIN document_request_items i"
                + " ON i.id = cf.request_item_id WHERE i.request_id = ?",
            Long.class,
            requestId);
    String firstName =
        jdbc
            .queryForList(
                "SELECT first_name FROM customers WHERE id = ? AND dealership_id = ?",
                String.class,
                r.get("customer_id"),
                link.dealershipId())
            .stream()
            .findFirst()
            .orElse(null);
    Instant expires = toInstant(r.get("link_expires"));
    return new CustomerUploadDtos.PublicRequest(
        documents.dealershipName(link.dealershipId()),
        firstName,
        (String) r.get("message"),
        "OPEN".equals(r.get("status")),
        expires,
        (int) Math.max(0, MAX_FILES_PER_REQUEST - (used == null ? 0 : used)),
        items);
  }

  private static DomainException invalid() {
    return new DomainException(
        ErrorCode.INVALID_TOKEN,
        "This link is no longer valid. Please contact the dealership for a new one.");
  }

  private static Instant toInstant(Object value) {
    if (value == null) {
      return null;
    }
    if (value instanceof java.sql.Timestamp t) {
      return t.toInstant();
    }
    if (value instanceof java.time.OffsetDateTime o) {
      return o.toInstant();
    }
    return (Instant) value;
  }

  private static String inetOrNull(String ip) {
    if (ip == null || !ip.matches("^[0-9A-Fa-f:.]{2,45}$")) {
      return null;
    }
    return ip;
  }
}
