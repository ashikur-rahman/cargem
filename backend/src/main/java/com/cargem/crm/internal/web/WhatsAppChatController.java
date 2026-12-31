package com.cargem.crm.internal.web;

import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppChat;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppIntakeChat;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppIntakeDecided;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppIntakeList;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppIntakeState;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppMatch;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppMessage;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppPlaced;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppSend;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppTemplate;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppUnread;
import com.cargem.crm.internal.service.WhatsAppChatService;
import com.cargem.crm.internal.service.WhatsAppIntakeService;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** WhatsApp chats on leads (EP-WA-004 to EP-WA-019, ADR-161 and ADR-170). */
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
  private final WhatsAppIntakeService intake;

  public WhatsAppChatController(
      WhatsAppChatService chats,
      WhatsAppSender sender,
      WhatsAppMediaService media,
      WhatsAppIntakeService intake) {
    this.chats = chats;
    this.sender = sender;
    this.media = media;
    this.intake = intake;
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

  /** EP-WA-015: chats of people Cargem does not know (ADR-170). */
  @GetMapping("/whatsapp/intake")
  @PreAuthorize(PLACES)
  public WhatsAppIntakeList intake(
      @RequestParam(required = false) String state,
      @RequestParam(required = false) String q,
      @RequestParam(defaultValue = "0") int page) {
    return intake.list(state, q, page);
  }

  /** EP-WA-016. */
  @GetMapping("/whatsapp/intake/{conversationId}")
  @PreAuthorize(PLACES)
  public WhatsAppIntakeChat intakeChat(@PathVariable String conversationId) {
    return intake.chat(conversationId);
  }

  /** EP-WA-019: a lead of it, or an existing customer's. */
  @PostMapping("/whatsapp/intake/{conversationId}/match")
  @PreAuthorize(PLACES)
  public WhatsAppPlaced place(
      @PathVariable String conversationId, @Valid @RequestBody WhatsAppMatch request) {
    return intake.place(conversationId, request);
  }

  /** EP-WA-017: to junk, blocked, or back to new. */
  @PostMapping("/whatsapp/intake/{conversationId}/state")
  @PreAuthorize(PLACES)
  public WhatsAppIntakeDecided decide(
      @PathVariable String conversationId, @Valid @RequestBody WhatsAppIntakeState request) {
    return intake.decide(conversationId, request.state());
  }

  /** EP-WA-018: erases a chat in junk or blocked for good. */
  @DeleteMapping("/whatsapp/intake/{conversationId}")
  @PreAuthorize(PLACES)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable String conversationId) {
    intake.delete(conversationId);
  }

  /** EP-WA-009. */
  @PostMapping("/whatsapp/chats/{conversationId}/match")
  @PreAuthorize(PLACES)
  public WhatsAppPlaced match(
      @PathVariable String conversationId, @Valid @RequestBody WhatsAppMatch request) {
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
