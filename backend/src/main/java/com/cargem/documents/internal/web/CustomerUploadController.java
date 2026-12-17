package com.cargem.documents.internal.web;

import com.cargem.documents.api.CustomerUploadDtos;
import com.cargem.documents.internal.service.CustomerUploadService;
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
 * Document requests and uploaded customer files for staff (EP-DOC-023, 026, 029, 030; EP-FILE-005;
 * ADR-124). Uploaded files are restricted: see {@link CustomerUploadService}.
 */
@RestController
@RequestMapping("/api/v1")
public class CustomerUploadController {

  private static final String GENERATE = "hasAuthority('" + Permissions.DOCUMENTS_GENERATE + "')";
  private static final String VIEW_CUSTOMER = "hasAuthority('" + Permissions.CUSTOMERS_VIEW + "')";
  private static final String VERIFY = "hasAuthority('" + Permissions.DOCUMENTS_VERIFY + "')";
  private static final String VIEW_FILES =
      "hasAuthority('" + Permissions.DOCUMENTS_VIEW_CUSTOMER_FILES + "')";

  private final CustomerUploadService uploads;

  public CustomerUploadController(CustomerUploadService uploads) {
    this.uploads = uploads;
  }

  /** EP-DOC-023. */
  @PostMapping("/crm/customers/{publicId}/document-requests")
  @PreAuthorize(GENERATE)
  public CustomerUploadDtos.RequestIssued request(
      @PathVariable String publicId, @Valid @RequestBody CustomerUploadDtos.RequestDocuments body) {
    return uploads.request(publicId, body);
  }

  /** EP-DOC-029. Files are absent without documents.view_customer_files (PROF-R-3). */
  @GetMapping("/crm/customers/{publicId}/uploads")
  @PreAuthorize(VIEW_CUSTOMER)
  public CustomerUploadDtos.Uploads uploads(@PathVariable String publicId) {
    return uploads.forCustomer(publicId);
  }

  /** EP-DOC-030. */
  @PostMapping("/document-requests/{publicId}/cancel")
  @PreAuthorize(GENERATE)
  public CustomerUploadDtos.DocumentRequest cancel(
      @PathVariable String publicId, @Valid @RequestBody CustomerUploadDtos.CancelRequest body) {
    return uploads.cancel(publicId, body);
  }

  /** EP-DOC-026. */
  @PostMapping("/customer-files/{publicId}/review")
  @PreAuthorize(VERIFY)
  public CustomerUploadDtos.CustomerFile review(
      @PathVariable String publicId, @Valid @RequestBody CustomerUploadDtos.Review body) {
    return uploads.review(publicId, body);
  }

  /**
   * EP-FILE-005, the one read path for a stored file (AGENTS.md §6.4): always an attachment, never
   * sniffed, never cached, and audited.
   */
  @GetMapping("/files/{publicId}")
  @PreAuthorize(VIEW_FILES)
  public ResponseEntity<InputStreamResource> file(@PathVariable String publicId) {
    CustomerUploadService.Download d = uploads.open(publicId);
    return ResponseEntity.ok()
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment()
                .filename(d.fileName(), StandardCharsets.UTF_8)
                .build()
                .toString())
        .header("X-Content-Type-Options", "nosniff")
        .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
        .contentType(MediaType.parseMediaType(d.mimeType()))
        .contentLength(d.sizeBytes())
        .body(new InputStreamResource(d.content()));
  }
}
