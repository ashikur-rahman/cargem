package com.cargem.documents.internal.web;

import com.cargem.documents.api.CustomerDocumentDtos;
import com.cargem.documents.internal.service.CustomerDocumentService;
import com.cargem.documents.internal.service.FinanceApplicationService;
import com.cargem.documents.internal.service.SignedCopyService;
import com.cargem.identity.api.Permissions;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Customer documents from the staff side (M-CUSTOMER-DOCUMENTS §3, §5; EP-DOC-013…019, 027): the
 * lead's documents card, sending the IDD and template messages, cancelling, the finance tracker and
 * the customer's repository. A salesperson reaches only leads they can see (the lead rules apply).
 */
@RestController
@RequestMapping("/api/v1")
public class CustomerDocumentController {

  private static final String GENERATE = "hasAuthority('" + Permissions.DOCUMENTS_GENERATE + "')";
  private static final String VIEW_LEAD = "hasAuthority('" + Permissions.CRM_VIEW_LEAD + "')";
  private static final String MOVE_LEAD = "hasAuthority('" + Permissions.CRM_MOVE_LEAD + "')";
  private static final String VIEW_CUSTOMER = "hasAuthority('" + Permissions.CUSTOMERS_VIEW + "')";

  private final CustomerDocumentService documents;
  private final FinanceApplicationService finance;
  private final com.cargem.documents.internal.service.BoardMarkerService markers;
  private final SignedCopyService signedCopies;

  public CustomerDocumentController(
      CustomerDocumentService documents,
      FinanceApplicationService finance,
      com.cargem.documents.internal.service.BoardMarkerService markers,
      SignedCopyService signedCopies) {
    this.documents = documents;
    this.finance = finance;
    this.markers = markers;
    this.signedCopies = signedCopies;
  }

  /**
   * EP-DOC-032. The signed (or acknowledged) PDF of a completed document, kept with the customer's
   * documents (ADR-130). Always an attachment, never sniffed or cached, and audited (AGENTS §6.4).
   */
  @GetMapping("/generated-documents/{publicId}/pdf")
  @PreAuthorize(VIEW_CUSTOMER)
  public ResponseEntity<InputStreamResource> signedPdf(@PathVariable String publicId) {
    SignedCopyService.Download d = signedCopies.download(publicId);
    return ResponseEntity.ok()
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment()
                .filename(d.fileName(), StandardCharsets.UTF_8)
                .build()
                .toString())
        .header("X-Content-Type-Options", "nosniff")
        .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
        .contentType(MediaType.APPLICATION_PDF)
        .contentLength(d.sizeBytes())
        .body(new InputStreamResource(d.content()));
  }

  /**
   * EP-DOC-031: IDD and finance markers for the board's cards. A POST because the board can hold
   * hundreds of ids; it reads only.
   */
  @org.springframework.web.bind.annotation.PostMapping("/crm/board/document-markers")
  @PreAuthorize(VIEW_LEAD)
  public java.util.List<CustomerDocumentDtos.BoardMarker> boardMarkers(
      @jakarta.validation.Valid @org.springframework.web.bind.annotation.RequestBody
          CustomerDocumentDtos.BoardMarkersRequest body) {
    return markers.markers(body.leads());
  }

  /** EP-DOC-027. */
  @GetMapping("/crm/leads/{publicId}/documents")
  @PreAuthorize(VIEW_LEAD)
  public CustomerDocumentDtos.LeadDocuments leadCard(@PathVariable String publicId) {
    return finance.leadCard(publicId);
  }

  /** EP-DOC-013. */
  @PostMapping("/crm/leads/{publicId}/idd")
  @PreAuthorize(GENERATE)
  public CustomerDocumentDtos.Issued sendIdd(
      @PathVariable String publicId, @Valid @RequestBody CustomerDocumentDtos.SendIdd body) {
    return documents.sendIdd(publicId, body);
  }

  /** EP-DOC-017. */
  @PostMapping("/crm/leads/{publicId}/documents")
  @PreAuthorize(GENERATE)
  public CustomerDocumentDtos.Issued issueDocument(
      @PathVariable String publicId, @Valid @RequestBody CustomerDocumentDtos.IssueDocument body) {
    return documents.issueDocument(publicId, body);
  }

  /** EP-DOC-028. The frozen document as the customer saw it, with its evidence. */
  @GetMapping("/generated-documents/{publicId}")
  @PreAuthorize(VIEW_CUSTOMER)
  public CustomerDocumentDtos.DocumentCopy document(@PathVariable String publicId) {
    return documents.copy(publicId);
  }

  /** EP-DOC-015. */
  @PostMapping("/crm/leads/{publicId}/template-messages")
  @PreAuthorize(GENERATE)
  public CustomerDocumentDtos.Delivery sendMessage(
      @PathVariable String publicId, @Valid @RequestBody CustomerDocumentDtos.SendMessage body) {
    return documents.sendMessage(publicId, body);
  }

  /** EP-DOC-016. */
  @PostMapping("/generated-documents/{publicId}/cancel")
  @PreAuthorize(GENERATE)
  public CustomerDocumentDtos.Document cancel(
      @PathVariable String publicId, @Valid @RequestBody CustomerDocumentDtos.Cancel body) {
    return documents.cancel(publicId, body);
  }

  /** EP-DOC-018. */
  @GetMapping("/crm/leads/{publicId}/finance-application")
  @PreAuthorize(VIEW_LEAD)
  public CustomerDocumentDtos.Finance financeApplication(@PathVariable String publicId) {
    return finance.forLead(publicId);
  }

  /** EP-DOC-019. */
  @PostMapping("/crm/leads/{publicId}/finance-application/status")
  @PreAuthorize(MOVE_LEAD)
  public CustomerDocumentDtos.Finance changeFinanceStatus(
      @PathVariable String publicId,
      @Valid @RequestBody CustomerDocumentDtos.ChangeFinanceStatus body) {
    return finance.change(publicId, body);
  }

  /** EP-DOC-014. */
  @GetMapping("/crm/customers/{publicId}/documents")
  @PreAuthorize(VIEW_CUSTOMER)
  public CustomerDocumentDtos.CustomerDocuments customerDocuments(@PathVariable String publicId) {
    return finance.customerRepository(publicId);
  }
}
