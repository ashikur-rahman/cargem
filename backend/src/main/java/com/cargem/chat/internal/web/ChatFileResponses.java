package com.cargem.chat.internal.web;

import com.cargem.chat.internal.service.ChatAttachmentService;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * The response for a chat file (ADR-131), with the headers AGENTS.md §6.4 requires of every
 * download: always an attachment, never sniffed, never cached.
 */
final class ChatFileResponses {

  private ChatFileResponses() {}

  static ResponseEntity<InputStreamResource> of(ChatAttachmentService.Download d) {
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
