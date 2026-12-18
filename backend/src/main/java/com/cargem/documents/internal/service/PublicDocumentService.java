package com.cargem.documents.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.crm.api.LeadDocumentsPort;
import com.cargem.documents.api.CustomerDocumentDtos;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import com.cargem.platform.api.tenancy.DealershipScoped;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The customer's side of a link (EP-DOC-020, EP-DOC-021; ADR-120): one document, no login, no
 * session. Every failure — unknown, revoked, expired, cancelled — is the same {@code INVALID_TOKEN}
 * and says nothing about the customer or the document (IDD-R-14, LINK-R-5).
 */
@Service
public class PublicDocumentService {

  /**
   * Acts for one dealership while a link is being served, so tenancy and the audit trail know whose
   * record this is (as the mailbox connector does, ADR-102). It carries no user and no authority.
   */
  record CustomerLinkPrincipal(long dealershipId) implements DealershipScoped {}

  /** A link found by its token's hash. */
  public record LinkRef(long id, long dealershipId) {}

  private final JdbcTemplate jdbc;
  private final AuditPort audit;
  private final LeadDocumentsPort crm;
  private final CustomerDocumentService documents;
  private final SignedCopyService signedCopies;
  private final ObjectMapper json;
  private final Clock clock;

  /** The second box on a signature (SIG-R-2), recorded with the document's own consent wording. */
  public static final String E_SIGN_CONSENT =
      "I agree to sign this document electronically. My typed name and drawn signature have the"
          + " same effect as signing it on paper.";

  /** The signature box the page draws in, in points (ADR-123). */
  static final int PAD_WIDTH = 600;

  static final int PAD_HEIGHT = 200;

  public PublicDocumentService(
      JdbcTemplate jdbc,
      AuditPort audit,
      LeadDocumentsPort crm,
      CustomerDocumentService documents,
      SignedCopyService signedCopies,
      ObjectMapper json,
      Clock clock) {
    this.jdbc = jdbc;
    this.audit = audit;
    this.crm = crm;
    this.documents = documents;
    this.signedCopies = signedCopies;
    this.json = json;
    this.clock = clock;
  }

  /** The link a token opens, if any; nothing else is looked at before this succeeds. */
  public Optional<LinkRef> find(String token) {
    if (!CustomerLinks.wellFormed(token)) {
      return Optional.empty();
    }
    return jdbc
        .query(
            "SELECT id, dealership_id FROM customer_links WHERE token_hash = ?"
                + " AND purpose = 'DOCUMENT'",
            (rs, i) -> new LinkRef(rs.getLong("id"), rs.getLong("dealership_id")),
            CustomerLinks.hash(token))
        .stream()
        .findFirst();
  }

  /** Runs {@code work} as the link's dealership, restoring the anonymous context afterwards. */
  public <T> T within(LinkRef link, Supplier<T> work) {
    SecurityContext previous = SecurityContextHolder.getContext();
    SecurityContext scoped = SecurityContextHolder.createEmptyContext();
    scoped.setAuthentication(
        new UsernamePasswordAuthenticationToken(
            new CustomerLinkPrincipal(link.dealershipId()), null, List.of()));
    SecurityContextHolder.setContext(scoped);
    try {
      return work.get();
    } finally {
      SecurityContextHolder.setContext(previous);
    }
  }

  /** EP-DOC-020. The first open marks the document viewed (DST-R-1) and notes it on the lead. */
  @Transactional
  public CustomerDocumentDtos.PublicDocument view(LinkRef link) {
    Row row = requireLive(link, true);
    Instant now = clock.instant();
    jdbc.update(
        "UPDATE customer_links SET use_count = use_count + 1,"
            + " first_used_at = COALESCE(first_used_at, ?), last_used_at = ? WHERE id = ?",
        CustomerDocumentService.ts(now),
        CustomerDocumentService.ts(now),
        link.id());
    if (row.firstViewedAt() == null) {
      jdbc.update(
          "UPDATE generated_documents SET first_viewed_at = ?,"
              + " status = CASE WHEN status IN ('PENDING', 'SENT') THEN 'VIEWED' ELSE status END,"
              + " version = version + 1, updated_at = ? WHERE id = ?",
          CustomerDocumentService.ts(now),
          CustomerDocumentService.ts(now),
          row.documentId());
      audit.record(
          AuditAction.DOCUMENT_VIEWED,
          "GENERATED_DOCUMENT",
          row.documentId(),
          null,
          null,
          Map.of("linkId", link.id(), "reference", row.reference()));
      if (row.leadId() != null) {
        crm.customerActivityNote(
            link.dealershipId(),
            row.leadId(),
            "The customer opened " + row.title() + " (" + row.reference() + ").");
      }
    }
    return page(requireLive(link, false));
  }

  /**
   * EP-DOC-021. Records the evidence once (IDD-R-8); a second press returns the same receipt. The
   * consent box must be ticked (IDD-R-6).
   */
  @Transactional
  public CustomerDocumentDtos.PublicDocument acknowledge(
      LinkRef link, boolean consent, String ipAddress, String userAgent) {
    Row row = requireLive(link, true);
    if (row.signatureRequired()) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "This document is signed, not acknowledged");
    }
    if (!row.acknowledgementRequired()) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "This document does not need acknowledging");
    }
    if ("ACKNOWLEDGED".equals(row.status())) {
      return page(row);
    }
    if (!consent) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "Tick the box to confirm that you agree");
    }
    Instant now = clock.instant();
    jdbc.update(
        """
        INSERT INTO document_acknowledgements
          (dealership_id, generated_document_id, customer_id, customer_link_id, kind, method,
           template_version_no, body_sha256, consent_text, ip_address, user_agent, acknowledged_at)
        VALUES (?, ?, ?, ?, 'ACKNOWLEDGEMENT', 'CUSTOMER_LINK', ?, ?, ?, ?::inet, ?, ?)
        """,
        link.dealershipId(),
        row.documentId(),
        row.customerId(),
        link.id(),
        row.versionNo(),
        row.hash(),
        row.consentText() == null ? "" : row.consentText(),
        inetOrNull(ipAddress),
        truncate(userAgent, 400),
        CustomerDocumentService.ts(now));
    complete(link, row, "ACKNOWLEDGED", now);
    audit.record(
        AuditAction.DOCUMENT_ACKNOWLEDGED,
        "GENERATED_DOCUMENT",
        row.documentId(),
        null,
        null,
        Map.of(
            "linkId", link.id(),
            "reference", row.reference(),
            "versionNo", row.versionNo(),
            "template", row.templateCode()));
    if (row.leadId() != null) {
      String note =
          CustomerDocumentService.IDD.equals(row.templateCode())
              ? "The customer acknowledged the Initial Document Disclosure ("
                  + row.reference()
                  + ") and gave permission for a credit check. This is not an approval of"
                  + " finance."
              : "The customer acknowledged " + row.title() + " (" + row.reference() + ").";
      crm.customerActivityNote(link.dealershipId(), row.leadId(), note);
    }
    return page(requireLive(link, false));
  }

  /**
   * EP-DOC-022 (ADR-123, SIG-R-1..5). The customer types their name, draws a signature and ticks
   * the document's consent and the electronic-signature box. The strokes, the name and the evidence
   * of IDD-R-8 are kept once; a second press returns the same receipt.
   */
  @Transactional
  public CustomerDocumentDtos.PublicDocument sign(
      LinkRef link, CustomerDocumentDtos.Sign body, String ipAddress, String userAgent) {
    Row row = requireLive(link, true);
    if (!row.signatureRequired()) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "This document is acknowledged, not signed");
    }
    if ("SIGNED".equals(row.status())) {
      return page(row);
    }
    if (row.consentText() != null && !Boolean.TRUE.equals(body.consent())) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "Tick the box to confirm that you agree");
    }
    if (!Boolean.TRUE.equals(body.electronicSignature())) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "Tick the box to agree to sign electronically");
    }
    String name = body.signerName() == null ? "" : body.signerName().strip();
    if (name.length() < 2 || name.chars().anyMatch(Character::isISOControl)) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "Type your full name");
    }
    String strokes = strokes(body.strokes());
    String consentText =
        row.consentText() == null ? E_SIGN_CONSENT : row.consentText() + "\n" + E_SIGN_CONSENT;
    Instant now = clock.instant();
    jdbc.update(
        """
        INSERT INTO document_acknowledgements
          (dealership_id, generated_document_id, customer_id, customer_link_id, kind, method,
           template_version_no, body_sha256, consent_text, ip_address, user_agent, signer_name,
           signature_strokes, signature_sha256, acknowledged_at)
        VALUES (?, ?, ?, ?, 'SIGNATURE', 'CUSTOMER_LINK', ?, ?, ?, ?::inet, ?, ?, ?::jsonb, ?, ?)
        """,
        link.dealershipId(),
        row.documentId(),
        row.customerId(),
        link.id(),
        row.versionNo(),
        row.hash(),
        consentText,
        inetOrNull(ipAddress),
        truncate(userAgent, 400),
        name,
        strokes,
        CustomerLinks.sha256(strokes),
        CustomerDocumentService.ts(now));
    complete(link, row, "SIGNED", now);
    audit.record(
        AuditAction.DOCUMENT_SIGNED,
        "GENERATED_DOCUMENT",
        row.documentId(),
        null,
        null,
        Map.of(
            "linkId", link.id(),
            "reference", row.reference(),
            "versionNo", row.versionNo(),
            "template", row.templateCode()));
    if (row.leadId() != null) {
      String note =
          CustomerDocumentService.IDD.equals(row.templateCode())
              ? "The customer signed the Initial Document Disclosure ("
                  + row.reference()
                  + ") and gave permission for a credit check. This is not an approval of"
                  + " finance."
              : "The customer signed " + row.title() + " (" + row.reference() + ").";
      crm.customerActivityNote(link.dealershipId(), row.leadId(), note);
    }
    return page(requireLive(link, false));
  }

  /**
   * Checks the drawn signature and returns it as stored: strokes of [x, y] points inside the pad,
   * enough of them to be a signature and few enough to stay small.
   */
  private String strokes(List<List<List<Integer>>> strokes) {
    int points = 0;
    for (List<List<Integer>> stroke : strokes == null ? List.<List<List<Integer>>>of() : strokes) {
      if (stroke == null || stroke.isEmpty() || stroke.size() > 2000) {
        throw unreadableSignature();
      }
      for (List<Integer> p : stroke) {
        if (p == null
            || p.size() != 2
            || p.get(0) == null
            || p.get(1) == null
            || p.get(0) < 0
            || p.get(0) > PAD_WIDTH
            || p.get(1) < 0
            || p.get(1) > PAD_HEIGHT) {
          throw unreadableSignature();
        }
      }
      points += stroke.size();
    }
    if (points < 10) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "Draw your signature in the box");
    }
    if (points > 6000) {
      throw unreadableSignature();
    }
    try {
      return json.writeValueAsString(strokes);
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("Signature strokes could not be written", e);
    }
  }

  private static DomainException unreadableSignature() {
    return new DomainException(
        ErrorCode.VALIDATION_FAILED, "The signature could not be read. Clear it and sign again.");
  }

  /** Marks the document done and records the link's use, in the caller's transaction. */
  private void complete(LinkRef link, Row row, String status, Instant now) {
    jdbc.update(
        "UPDATE generated_documents SET status = ?, completed_at = ?,"
            + " first_viewed_at = COALESCE(first_viewed_at, ?), version = version + 1,"
            + " updated_at = ? WHERE id = ?",
        status,
        CustomerDocumentService.ts(now),
        CustomerDocumentService.ts(now),
        CustomerDocumentService.ts(now),
        row.documentId());
    jdbc.update(
        "UPDATE customer_links SET last_used_at = ?, use_count = use_count + 1 WHERE id = ?",
        CustomerDocumentService.ts(now),
        link.id());
    signedCopies.keepQuietly(link.dealershipId(), row.documentId());
  }

  // ---------------------------------------------------------------- internals

  private record Row(
      long documentId,
      long customerId,
      Long leadId,
      String reference,
      String templateCode,
      String title,
      String status,
      int versionNo,
      String hash,
      String consentText,
      boolean acknowledgementRequired,
      boolean signatureRequired,
      Instant expiresAt,
      Instant firstViewedAt,
      String renderedBlocks) {}

  private Row requireLive(LinkRef link, boolean lock) {
    List<Map<String, Object>> found =
        jdbc.queryForList(
            "SELECT l.revoked_at, l.expires_at AS link_expires, g.id, g.customer_id, g.lead_id,"
                + " g.reference, g.template_code, g.title, g.status, g.template_version_no,"
                + " g.body_sha256, g.consent_text, g.acknowledgement_required,"
                + " g.signature_required, g.expires_at, g.first_viewed_at,"
                + " g.rendered_blocks::text AS blocks"
                + " FROM customer_links l JOIN generated_documents g"
                + " ON g.id = l.generated_document_id AND g.dealership_id = l.dealership_id"
                + " WHERE l.id = ? AND l.dealership_id = ?"
                + (lock ? " FOR UPDATE OF g" : ""),
            link.id(),
            link.dealershipId());
    if (found.isEmpty()) {
      throw invalid();
    }
    Map<String, Object> r = found.get(0);
    Instant now = clock.instant();
    Instant linkExpires = toInstant(r.get("link_expires"));
    if (r.get("revoked_at") != null
        || linkExpires == null
        || linkExpires.isBefore(now)
        || "CANCELLED".equals(r.get("status"))
        || "EXPIRED".equals(r.get("status"))) {
      throw invalid();
    }
    return new Row(
        ((Number) r.get("id")).longValue(),
        ((Number) r.get("customer_id")).longValue(),
        r.get("lead_id") == null ? null : ((Number) r.get("lead_id")).longValue(),
        (String) r.get("reference"),
        (String) r.get("template_code"),
        (String) r.get("title"),
        (String) r.get("status"),
        ((Number) r.get("template_version_no")).intValue(),
        (String) r.get("body_sha256"),
        (String) r.get("consent_text"),
        (Boolean) r.get("acknowledgement_required"),
        (Boolean) r.get("signature_required"),
        toInstant(r.get("expires_at")),
        toInstant(r.get("first_viewed_at")),
        (String) r.get("blocks"));
  }

  private CustomerDocumentDtos.PublicDocument page(Row row) {
    CustomerDocumentDtos.Receipt receipt =
        jdbc
            .query(
                "SELECT acknowledged_at, template_version_no, body_sha256, signer_name,"
                    + " signature_strokes::text AS strokes"
                    + " FROM document_acknowledgements WHERE generated_document_id = ?",
                (rs, i) ->
                    new CustomerDocumentDtos.Receipt(
                        CustomerDocumentService.instant(rs, "acknowledged_at"),
                        row.reference(),
                        rs.getInt("template_version_no"),
                        rs.getString("body_sha256"),
                        rs.getString("signer_name"),
                        documents.readStrokes(rs.getString("strokes"))),
                row.documentId())
            .stream()
            .findFirst()
            .orElse(null);
    long dealership =
        jdbc.queryForObject(
            "SELECT dealership_id FROM generated_documents WHERE id = ?",
            Long.class,
            row.documentId());
    String status =
        switch (row.status()) {
          case "ACKNOWLEDGED", "SIGNED" -> row.status();
          default -> "OPEN";
        };
    return new CustomerDocumentDtos.PublicDocument(
        documents.dealershipName(dealership),
        row.reference(),
        row.title(),
        documents.readBlocks(row.renderedBlocks()),
        status,
        row.acknowledgementRequired(),
        row.signatureRequired(),
        row.consentText(),
        row.expiresAt(),
        receipt);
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

  /** Only a literal IP reaches the inet column; anything else is recorded as unknown. */
  private static String inetOrNull(String ip) {
    if (ip == null || !ip.matches("^[0-9A-Fa-f:.]{2,45}$")) {
      return null;
    }
    return ip;
  }

  private static String truncate(String s, int max) {
    return s == null || s.length() <= max ? s : s.substring(0, max);
  }
}
