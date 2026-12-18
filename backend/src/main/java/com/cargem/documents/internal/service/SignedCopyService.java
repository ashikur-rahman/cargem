package com.cargem.documents.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.documents.api.CustomerDocumentDtos;
import com.cargem.documents.api.CustomerDocumentDtos.Delivery;
import com.cargem.documents.api.CustomerDocumentDtos.Document;
import com.cargem.documents.api.CustomerDocumentDtos.Evidence;
import com.cargem.documents.api.TemplateDtos;
import com.cargem.platform.api.FileStorage;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.io.InputStream;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The signed copy of a customer document as a PDF (ADR-130): the frozen text, who sent it and when,
 * and the evidence of what the customer did, with the drawn signature. It is made once, when the
 * customer signs or acknowledges through their link, and kept with the customer's documents; a
 * document completed before this existed gets its copy on the first download. The copy is built
 * only from frozen records, so making it later gives the same content.
 */
@Service
public class SignedCopyService {

  private static final Logger log = LoggerFactory.getLogger(SignedCopyService.class);
  private static final ZoneId LONDON = ZoneId.of("Europe/London");
  private static final DateTimeFormatter WHEN =
      DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.UK);
  private static final Map<String, String> CHANNEL =
      Map.of("EMAIL", "email", "LINK_COPIED", "a copied link", "WHATSAPP_CLICK", "WhatsApp");

  /** What the download endpoint streams. */
  public record Download(String fileName, long sizeBytes, InputStream content) {}

  private final JdbcTemplate jdbc;
  private final CustomerDocumentService documents;
  private final FileStorage storage;
  private final AuditPort audit;
  private final Clock clock;

  public SignedCopyService(
      JdbcTemplate jdbc,
      CustomerDocumentService documents,
      FileStorage storage,
      AuditPort audit,
      Clock clock) {
    this.jdbc = jdbc;
    this.documents = documents;
    this.storage = storage;
    this.audit = audit;
    this.clock = clock;
  }

  /**
   * EP-DOC-032. The signed PDF of a completed document for a staff reader who may see it (the
   * document's lead rules apply, as for its copy); made and kept now if it was not made at signing.
   * Every download is audited.
   */
  @Transactional
  public Download download(String documentPublicId) {
    CustomerDocumentDtos.DocumentCopy copy = documents.copy(documentPublicId);
    long d = documents.me().dealershipId();
    UUID id = CustomerDocumentService.uuid(documentPublicId);
    Map<String, Object> row =
        jdbc
            .queryForList(
                "SELECT id, status, signed_pdf_file_id FROM generated_documents"
                    + " WHERE public_id = ? AND dealership_id = ? FOR UPDATE",
                id,
                d)
            .stream()
            .findFirst()
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Document not found"));
    String status = (String) row.get("status");
    if (!"SIGNED".equals(status) && !"ACKNOWLEDGED".equals(status)) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED,
          "The customer has not signed or acknowledged this document yet");
    }
    long documentId = ((Number) row.get("id")).longValue();
    Long fileId =
        row.get("signed_pdf_file_id") == null
            ? null
            : ((Number) row.get("signed_pdf_file_id")).longValue();
    FileStorage.Stored stored = fileId == null ? null : storage.find(fileId).orElse(null);
    if (stored == null) {
      stored = keep(d, documentId, copy, documents.me().id());
    }
    audit.record(
        AuditAction.DOCUMENT_DOWNLOADED,
        "GENERATED_DOCUMENT",
        documentId,
        null,
        null,
        Map.of("reference", String.valueOf(copy.document().reference()), "copy", "SIGNED_PDF"));
    return new Download(stored.originalFilename(), stored.sizeBytes(), storage.open(stored.id()));
  }

  /**
   * Makes and keeps the copy as the customer completes the document, in the same transaction. A
   * failure here is logged and does not undo the signature: the first download makes the copy.
   */
  void keepQuietly(long d, long documentId) {
    try {
      documents.frozenCopy(d, documentId).ifPresent(copy -> keep(d, documentId, copy, null));
    } catch (RuntimeException ex) {
      log.warn(
          "Signed copy of document {} not made now; it is made on first download", documentId, ex);
    }
  }

  private FileStorage.Stored keep(
      long d, long documentId, CustomerDocumentDtos.DocumentCopy copy, Long by) {
    byte[] pdf = render(copy, customerName(d, documentId));
    String name = fileName(copy.document());
    FileStorage.Stored stored = storage.store(d, pdf, name, "application/pdf", by);
    jdbc.update(
        "UPDATE generated_documents SET signed_pdf_file_id = ? WHERE id = ? AND dealership_id = ?",
        stored.id(),
        documentId,
        d);
    return stored;
  }

  /** The PDF itself; package-private for the layout test. */
  byte[] render(CustomerDocumentDtos.DocumentCopy copy, String customerName) {
    Document doc = copy.document();
    Evidence e = doc.evidence();
    SimplePdf pdf =
        new SimplePdf(
            copy.dealershipName()
                + "  \u00b7  "
                + doc.reference()
                + "  \u00b7  fingerprint "
                + (e == null ? "" : e.bodySha256().substring(0, 12)));
    pdf.small(copy.dealershipName());
    pdf.space(2);
    pdf.title(doc.title());
    pdf.small(
        doc.reference()
            + "  \u00b7  version "
            + doc.templateVersionNo()
            + (customerName.isBlank() ? "" : "  \u00b7  for " + customerName));
    pdf.rule();
    for (TemplateDtos.Block b : copy.blocks()) {
      switch (b.kind()) {
        case "HEADING" -> pdf.heading(runs(b.items().isEmpty() ? List.of() : b.items().get(0)));
        case "BULLETS" -> b.items().forEach(item -> pdf.bullet(runs(item)));
        default -> {
          for (List<TemplateDtos.Span> line : b.items()) {
            pdf.paragraph(runs(line));
          }
          pdf.space(5);
        }
      }
    }
    pdf.rule();
    boolean signed = e != null && "SIGNATURE".equals(e.kind());
    pdf.heading(
        List.of(
            new SimplePdf.Run(
                signed ? "Signed by the customer" : "Acknowledged by the customer", true)));
    if (e != null) {
      if (e.signerName() != null) {
        pdf.field("Name typed", e.signerName(), false);
      }
      if (e.signature() != null && !e.signature().isEmpty()) {
        pdf.label("Signature");
        pdf.signature(
            e.signature(), PublicDocumentService.PAD_WIDTH, PublicDocumentService.PAD_HEIGHT, 220);
      }
      pdf.field(signed ? "Signed" : "Acknowledged", when(e.at()), false);
    }
    pdf.field("Sent by", sentBy(doc), false);
    pdf.field("Sent", sentHow(doc), false);
    if (doc.firstViewedAt() != null) {
      pdf.field("First opened by the customer", when(doc.firstViewedAt()), false);
    }
    if (e != null) {
      pdf.field("IP address", e.ipAddress(), false);
      pdf.field("Device", e.userAgent(), false);
      pdf.field("Template version", String.valueOf(e.templateVersionNo()), false);
      pdf.field("Document fingerprint (SHA-256 of the text above)", e.bodySha256(), true);
      pdf.field("Consent shown", e.consentText(), false);
    }
    pdf.space(4);
    pdf.small(
        "Copy made "
            + when(clock.instant())
            + " (UK time) from the record kept by "
            + copy.dealershipName()
            + ".");
    return pdf.toBytes(doc.title() + " " + doc.reference());
  }

  private static List<SimplePdf.Run> runs(List<TemplateDtos.Span> spans) {
    List<SimplePdf.Run> out = new ArrayList<>();
    for (TemplateDtos.Span s : spans) {
      out.add(new SimplePdf.Run(s.text(), s.bold()));
    }
    return out;
  }

  /** Who sent the document: the sender of the first delivery, else whoever issued it. */
  static String sentBy(Document doc) {
    Optional<Delivery> first = firstDelivery(doc);
    return first
        .map(Delivery::sentByName)
        .filter(n -> n != null && !n.isBlank())
        .orElse(doc.issuedByName());
  }

  static String sentHow(Document doc) {
    Optional<Delivery> first = firstDelivery(doc);
    if (first.isEmpty()) {
      return doc.sentAt() == null ? "Not recorded" : when(doc.sentAt());
    }
    Delivery x = first.get();
    String how = CHANNEL.getOrDefault(x.channel(), x.channel());
    String to = x.recipient() == null || x.recipient().isBlank() ? "" : " to " + x.recipient();
    return when(x.sentAt()) + " by " + how + to;
  }

  /** The first delivery that did not fail; an email Microsoft 365 refused never reached anyone. */
  private static Optional<Delivery> firstDelivery(Document doc) {
    List<Delivery> all = doc.deliveries() == null ? List.of() : doc.deliveries();
    return all.stream()
        .filter(x -> x.sentAt() != null && !"FAILED".equals(x.status()))
        .min((a, b) -> a.sentAt().compareTo(b.sentAt()));
  }

  private static String when(Instant at) {
    return at == null ? "Not recorded" : WHEN.format(at.atZone(LONDON));
  }

  private static String fileName(Document doc) {
    String title = doc.title().replaceAll("[^A-Za-z0-9 ]", "").trim().replaceAll("\\s+", "-");
    return (title.isEmpty() ? "Document" : title) + "-" + doc.reference() + "-signed.pdf";
  }

  private String customerName(long d, long documentId) {
    return jdbc
        .queryForList(
            "SELECT trim(concat_ws(' ', c.first_name, c.last_name)) FROM generated_documents g"
                + " JOIN customers c ON c.id = g.customer_id"
                + " WHERE g.id = ? AND g.dealership_id = ?",
            String.class,
            documentId,
            d)
        .stream()
        .findFirst()
        .orElse("");
  }
}
