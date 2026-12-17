package com.cargem.documents.internal.web;

import com.cargem.documents.api.CustomerDocumentDtos;
import com.cargem.documents.internal.service.PublicDocumentService;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import com.cargem.platform.internal.service.RateLimitService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.time.Duration;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The customer link (EP-DOC-020, EP-DOC-021, EP-DOC-022; ADR-120, ADR-123). Public by design: the
 * token is the only credential, it opens one document, and it creates no session. CSRF stays on
 * (the page fetches the token first, as the sign-in page does). Throttled per address and per token
 * (LINK-R-5); the responses are never cached, indexed or sent as a referrer (LINK-R-6).
 */
@RestController
@RequestMapping("/api/v1/public/documents")
public class PublicDocumentController {

  private static final Duration WINDOW = Duration.ofMinutes(10);

  private final PublicDocumentService documents;
  private final RateLimitService rateLimit;

  public PublicDocumentController(PublicDocumentService documents, RateLimitService rateLimit) {
    this.documents = documents;
    this.rateLimit = rateLimit;
  }

  @GetMapping("/{token}")
  @PreAuthorize("permitAll()")
  public CustomerDocumentDtos.PublicDocument view(
      @PathVariable String token, HttpServletRequest request, HttpServletResponse response) {
    protect(response);
    throttle(request, token, 60);
    PublicDocumentService.LinkRef link =
        documents.find(token).orElseThrow(PublicDocumentController::invalid);
    return documents.within(link, () -> documents.view(link));
  }

  @PostMapping("/{token}/acknowledge")
  @PreAuthorize("permitAll()")
  public CustomerDocumentDtos.PublicDocument acknowledge(
      @PathVariable String token,
      @Valid @RequestBody CustomerDocumentDtos.Acknowledge body,
      HttpServletRequest request,
      HttpServletResponse response) {
    protect(response);
    throttle(request, token, 10);
    PublicDocumentService.LinkRef link =
        documents.find(token).orElseThrow(PublicDocumentController::invalid);
    return documents.within(
        link,
        () ->
            documents.acknowledge(
                link,
                Boolean.TRUE.equals(body.consent()),
                request.getRemoteAddr(),
                request.getHeader("User-Agent")));
  }

  /** EP-DOC-022 (ADR-123): typed name, drawn signature and both consent boxes. */
  @PostMapping("/{token}/sign")
  @PreAuthorize("permitAll()")
  public CustomerDocumentDtos.PublicDocument sign(
      @PathVariable String token,
      @Valid @RequestBody CustomerDocumentDtos.Sign body,
      HttpServletRequest request,
      HttpServletResponse response) {
    protect(response);
    throttle(request, token, 10);
    PublicDocumentService.LinkRef link =
        documents.find(token).orElseThrow(PublicDocumentController::invalid);
    return documents.within(
        link,
        () -> documents.sign(link, body, request.getRemoteAddr(), request.getHeader("User-Agent")));
  }

  private void throttle(HttpServletRequest request, String token, int perToken) {
    rateLimit.check("public-doc:ip:" + request.getRemoteAddr(), 120, WINDOW);
    // The token is a credential: the key holds a prefix only, enough to tell links apart.
    String prefix = token == null ? "" : token.substring(0, Math.min(12, token.length()));
    rateLimit.check("public-doc:token:" + prefix, perToken, WINDOW);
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
