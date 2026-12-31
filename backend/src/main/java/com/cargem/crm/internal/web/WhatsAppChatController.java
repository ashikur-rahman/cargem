package com.cargem.crm.internal.web;

import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppChat;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppMatch;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppMessage;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppPlaced;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppSend;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppTemplate;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppUnread;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppWaiting;
import com.cargem.crm.internal.service.WhatsAppChatService;
import com.cargem.crm.internal.service.WhatsAppMediaService;
import com.cargem.crm.internal.service.WhatsAppSender;
import com.cargem.identity.api.Permissions;
import jakarta.validation.Valid;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.core.io.AbstractResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** WhatsApp chats on leads (EP-WA-004 to EP-WA-012, ADR-161). */
@RestController
@RequestMapping("/api/v1/crm")
public class WhatsAppChatController {

  /** Reading and answering chats, on leads the caller may open. */
  private static final String USES =
      "hasAuthority('"
          + Permissions.WHATSAPP_USE
          + "') and hasAuthority('"
          + Permissions.CRM_VIEW_LEAD
          + "')";

  /** Choosing whose chat it is. */
  private static final String PLACES =
      "hasAuthority('"
          + Permissions.WHATSAPP_USE
          + "') and hasAuthority('"
          + Permissions.CRM_ASSIGN_LEAD
          + "')";

  private final WhatsAppChatService chats;
  private final WhatsAppSender sender;
  private final WhatsAppMediaService media;

  public WhatsAppChatController(
      WhatsAppChatService chats, WhatsAppSender sender, WhatsAppMediaService media) {
    this.chats = chats;
    this.sender = sender;
    this.media = media;
  }

  /** EP-WA-004. */
  @GetMapping("/leads/{publicId}/whatsapp")
  @PreAuthorize(USES)
  public WhatsAppChat chat(
      @PathVariable String publicId, @RequestParam(required = false) Long before) {
    return chats.chat(publicId, before);
  }

  /** EP-WA-005: free text within 24 hours of the customer's last message, otherwise a template. */
  @PostMapping("/leads/{publicId}/whatsapp")
  @PreAuthorize(USES)
  @ResponseStatus(HttpStatus.CREATED)
  public WhatsAppMessage send(
      @PathVariable String publicId, @Valid @RequestBody WhatsAppSend request) {
    return sender.send(publicId, request);
  }

  /** EP-WA-006. */
  @PostMapping("/leads/{publicId}/whatsapp/read")
  @PreAuthorize(USES)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void read(@PathVariable String publicId) {
    sender.read(publicId);
  }

  /** EP-WA-007. */
  @GetMapping("/whatsapp/unread")
  @PreAuthorize(USES)
  public WhatsAppUnread unread() {
    return chats.unread();
  }

  /** EP-WA-008. */
  @GetMapping("/whatsapp/waiting")
  @PreAuthorize(PLACES)
  public List<WhatsAppWaiting> waiting() {
    return chats.waiting();
  }

  /** EP-WA-009. */
  @PostMapping("/whatsapp/chats/{conversationId}/match")
  @PreAuthorize(PLACES)
  public WhatsAppPlaced match(
      @PathVariable String conversationId, @RequestBody WhatsAppMatch request) {
    return chats.match(conversationId, request);
  }

  /** EP-WA-010: a new lead for the customer of a won or lost one whose chat goes on. */
  @PostMapping("/leads/{publicId}/whatsapp/new-lead")
  @PreAuthorize(USES)
  @ResponseStatus(HttpStatus.CREATED)
  public WhatsAppPlaced newLead(@PathVariable String publicId) {
    return chats.newLead(publicId);
  }

  /**
   * EP-WA-012: a customer's photo, voice note, video or document; audited. A {@link Resource}, so
   * that a player may ask for a part of it: Safari plays nothing otherwise.
   */
  @GetMapping("/whatsapp/messages/{messageId}/file")
  @PreAuthorize(USES)
  public ResponseEntity<Resource> file(@PathVariable long messageId) {
    WhatsAppMediaService.Download file = media.open(messageId);
    return ResponseEntity.ok()
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment()
                .filename(file.name(), StandardCharsets.UTF_8)
                .build()
                .toString())
        .header("X-Content-Type-Options", "nosniff")
        .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
        .contentType(MediaType.parseMediaType(file.mime()))
        .body(new StoredFile(file));
  }

  private static final class StoredFile extends AbstractResource {

    private final WhatsAppMediaService.Download file;

    StoredFile(WhatsAppMediaService.Download file) {
      this.file = file;
    }

    @Override
    public String getDescription() {
      return "a customer's file";
    }

    @Override
    public long contentLength() {
      return file.size();
    }

    @Override
    public InputStream getInputStream() {
      return file.content().open();
    }
  }

  /** EP-WA-011: the templates Meta has approved. */
  @GetMapping("/whatsapp/templates")
  @PreAuthorize(USES)
  public List<WhatsAppTemplate> templates() {
    return chats.templates();
  }
}
