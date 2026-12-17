package com.cargem.documents.internal.web;

import com.cargem.documents.api.CustomerUploadDtos;
import com.cargem.documents.internal.service.CustomerUploadService;
import com.cargem.documents.internal.service.PublicDocumentService;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import com.cargem.platform.internal.service.RateLimitService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * The customer's upload link (EP-DOC-024, EP-DOC-025; ADR-124). Public by design, like the document
 * link: the token is the only credential, it opens one request, and it creates no session. CSRF
 * stays on; throttled per address and per token; never cached, indexed or sent as a referrer.
 */
@RestController
@RequestMapping("/api/v1/public/document-requests")
public class PublicUploadController {

  private static final Duration WINDOW = Duration.ofMinutes(10);

  private final CustomerUploadService uploads;
  private final PublicDocumentService links;
  private final RateLimitService rateLimit;

  public PublicUploadController(
      CustomerUploadService uploads, PublicDocumentService links, RateLimitService rateLimit) {
    this.uploads = uploads;
    this.links = links;
    this.rateLimit = rateLimit;
  }

  /** EP-DOC-024. */
  @GetMapping("/{token}")
  @PreAuthorize("permitAll()")
  public CustomerUploadDtos.PublicRequest view(
      @PathVariable String token, HttpServletRequest request, HttpServletResponse response) {
    protect(response);
    throttle(request, token, 60);
    PublicDocumentService.LinkRef link =
        uploads.find(token).orElseThrow(PublicUploadController::invalid);
    return links.within(link, () -> uploads.view(link));
  }

  /** EP-DOC-025. One file for one requested item. */
  @PostMapping(value = "/{token}/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @PreAuthorize("permitAll()")
  public CustomerUploadDtos.PublicRequest upload(
      @PathVariable String token,
      @RequestParam("item") String item,
      @RequestPart("file") MultipartFile file,
      HttpServletRequest request,
      HttpServletResponse response) {
    protect(response);
    throttle(request, token, 20);
    PublicDocumentService.LinkRef link =
        uploads.find(token).orElseThrow(PublicUploadController::invalid);
    byte[] content;
    try {
      content = file.getBytes();
    } catch (IOException ex) {
      throw new UncheckedIOException(ex);
    }
    return links.within(
        link,
        () ->
            uploads.upload(
                link,
                item,
                content,
                file.getOriginalFilename(),
                file.getContentType(),
                request.getRemoteAddr()));
  }

  private void throttle(HttpServletRequest request, String token, int perToken) {
    rateLimit.check("public-upload:ip:" + request.getRemoteAddr(), 120, WINDOW);
    String prefix = token == null ? "" : token.substring(0, Math.min(12, token.length()));
    rateLimit.check("public-upload:token:" + prefix, perToken, WINDOW);
  }

  private static void protect(HttpServletResponse response) {
    response.setHeader("Referrer-Policy", "no-referrer");
    response.setHeader("Cache-Control", "no-store");
    response.setHeader("X-Robots-Tag", "noindex, nofollow");
  }

  private static DomainException invalid() {
    return new DomainException(
        ErrorCode.INVALID_TOKEN,
        "This link is no longer valid. Please contact the dealership for a new one.");
  }
}
