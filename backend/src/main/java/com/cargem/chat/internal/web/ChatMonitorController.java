package com.cargem.chat.internal.web;

import com.cargem.chat.api.ChatDtos;
import com.cargem.chat.internal.service.ChatMonitorService;
import com.cargem.identity.api.Permissions;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Read-only chat monitoring (EP-CHAT-020…025, ADR-127): {@code chat.monitor} only, GET only.
 * Opening a conversation, reading it and searching are audited by the service.
 */
@RestController
@RequestMapping("/api/v1/chat/monitor")
@PreAuthorize("hasAuthority('" + Permissions.CHAT_MONITOR + "')")
public class ChatMonitorController {

  private static final String MONITOR = "hasAuthority('" + Permissions.CHAT_MONITOR + "')";

  private final ChatMonitorService monitor;

  public ChatMonitorController(ChatMonitorService monitor) {
    this.monitor = monitor;
  }

  @GetMapping("/conversations")
  @PreAuthorize(MONITOR)
  public ChatDtos.MonitorConversations conversations(
      @RequestParam(required = false) String type,
      @RequestParam(required = false) Long person,
      @RequestParam(required = false) String group,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day,
      @RequestParam(required = false) Integer page) {
    return monitor.conversations(type, person, group, day, page);
  }

  @GetMapping("/conversations/{id}")
  @PreAuthorize(MONITOR)
  public ChatDtos.ConversationDetail conversation(@PathVariable long id) {
    return monitor.detail(id);
  }

  @GetMapping("/conversations/{id}/messages")
  @PreAuthorize(MONITOR)
  public ChatDtos.Messages messages(
      @PathVariable long id,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day,
      @RequestParam(required = false) Long before) {
    return monitor.messages(id, day, before);
  }

  @GetMapping("/search")
  @PreAuthorize(MONITOR)
  public ChatDtos.SearchResults search(
      @RequestParam String q,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day,
      @RequestParam(required = false) Integer page) {
    return monitor.search(q, day, page);
  }

  @GetMapping("/archives")
  @PreAuthorize(MONITOR)
  public ChatDtos.Archives archives(@RequestParam(required = false) Integer page) {
    return monitor.archives(page);
  }

  @GetMapping("/people")
  @PreAuthorize(MONITOR)
  public ChatDtos.MonitorPeople people() {
    return monitor.people();
  }
}
