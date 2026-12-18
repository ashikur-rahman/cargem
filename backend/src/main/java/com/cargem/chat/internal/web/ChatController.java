package com.cargem.chat.internal.web;

import com.cargem.chat.api.ChatDtos;
import com.cargem.chat.internal.service.ChatGroupService;
import com.cargem.chat.internal.service.ChatService;
import com.cargem.identity.api.Permissions;
import jakarta.validation.Valid;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * A person's own chat (EP-CHAT-001…014, ADR-125). Every endpoint needs {@code chat.use}; creating
 * and changing groups also needs {@code chat.create_group}, and the service adds the per-group
 * manager check. There is deliberately no endpoint that edits or deletes a message (ADR-127).
 */
@RestController
@RequestMapping("/api/v1/chat")
public class ChatController {

  private static final String USE = "hasAuthority('" + Permissions.CHAT_USE + "')";
  private static final String CREATE_GROUP =
      "hasAuthority('"
          + Permissions.CHAT_USE
          + "') and hasAuthority('"
          + Permissions.CHAT_CREATE_GROUP
          + "')";

  private final ChatService chats;
  private final ChatGroupService groups;

  public ChatController(ChatService chats, ChatGroupService groups) {
    this.chats = chats;
    this.groups = groups;
  }

  @GetMapping("/people")
  @PreAuthorize(USE)
  public ChatDtos.People people(@RequestParam(required = false) String q) {
    return chats.people(q);
  }

  @GetMapping("/conversations")
  @PreAuthorize(USE)
  public ChatDtos.Conversations conversations(@RequestParam(required = false) String filter) {
    return chats.conversations(filter);
  }

  @PostMapping("/conversations/private")
  @PreAuthorize(USE)
  public ChatDtos.ConversationDetail startPrivate(@Valid @RequestBody ChatDtos.StartPrivate body) {
    return chats.startPrivate(body.userId());
  }

  @GetMapping("/conversations/{id}")
  @PreAuthorize(USE)
  public ChatDtos.ConversationDetail conversation(@PathVariable long id) {
    return chats.detail(id);
  }

  @GetMapping("/conversations/{id}/messages")
  @PreAuthorize(USE)
  public ChatDtos.Messages messages(
      @PathVariable long id,
      @RequestParam(required = false) Long before,
      @RequestParam(required = false) Long after,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day,
      @RequestParam(required = false) Integer limit) {
    return chats.messages(id, before, after, day, limit);
  }

  @PostMapping("/conversations/{id}/messages")
  @PreAuthorize(USE)
  public ChatDtos.Message send(
      @PathVariable long id, @Valid @RequestBody ChatDtos.SendMessage body) {
    return chats.send(id, body);
  }

  @PostMapping("/conversations/{id}/read")
  @PreAuthorize(USE)
  public ChatDtos.Unread read(@PathVariable long id, @Valid @RequestBody ChatDtos.MarkRead body) {
    return chats.markRead(id, body.lastMessageId());
  }

  @GetMapping("/conversations/{id}/days")
  @PreAuthorize(USE)
  public ChatDtos.Days days(@PathVariable long id) {
    return chats.days(id);
  }

  @GetMapping("/unread")
  @PreAuthorize(USE)
  public ChatDtos.Unread unread() {
    return chats.unread();
  }

  @PostMapping("/groups")
  @PreAuthorize(CREATE_GROUP)
  public ChatDtos.ConversationDetail createGroup(@Valid @RequestBody ChatDtos.CreateGroup body) {
    return groups.create(body);
  }

  @PatchMapping("/groups/{id}")
  @PreAuthorize(CREATE_GROUP)
  public ChatDtos.ConversationDetail updateGroup(
      @PathVariable long id, @Valid @RequestBody ChatDtos.UpdateGroup body) {
    return groups.update(id, body);
  }

  @PutMapping("/groups/{id}/members/{userId}")
  @PreAuthorize(CREATE_GROUP)
  public ChatDtos.ConversationDetail addMember(@PathVariable long id, @PathVariable long userId) {
    return groups.addMember(id, userId);
  }

  /** A manager removes someone; anyone may name themselves to leave (EP-CHAT-012). */
  @DeleteMapping("/groups/{id}/members/{userId}")
  @PreAuthorize(USE)
  public ChatDtos.ConversationDetail removeMember(
      @PathVariable long id, @PathVariable long userId) {
    return groups.removeMember(id, userId);
  }

  @PutMapping("/groups/{id}/managers/{userId}")
  @PreAuthorize(CREATE_GROUP)
  public ChatDtos.ConversationDetail makeManager(@PathVariable long id, @PathVariable long userId) {
    return groups.makeManager(id, userId);
  }
}
