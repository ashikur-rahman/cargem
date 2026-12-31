package com.cargem.integration.internal.whatsapp;

import com.cargem.crm.api.WhatsAppInbox;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reads one saved call from Meta into messages and statuses (ADR-161). What Cargem does not know is
 * named, never dropped: an unknown kind of message still shows that something arrived.
 */
final class WhatsAppEventReader {

  /**
   * What one call holds for our number: what customers wrote, what staff {@code wrote} in WhatsApp
   * Business on the phone (ADR-165), and what became of our messages.
   */
  record Contents(
      List<WhatsAppInbox.Incoming> messages,
      List<WhatsAppInbox.Incoming> written,
      List<WhatsAppInbox.Progress> progress) {}

  /** Not something a customer wrote: notices about the person's account or number. */
  private static final Set<String> NOT_WRITTEN = Set.of("system", "request_welcome");

  /** Meta's name for messages staff write in WhatsApp Business on the phone. */
  static final String ON_PHONE = "smb_message_echoes";

  private WhatsAppEventReader() {}

  static Contents read(JsonNode root, String phoneNumberId) {
    List<WhatsAppInbox.Incoming> messages = new ArrayList<>();
    List<WhatsAppInbox.Incoming> written = new ArrayList<>();
    List<WhatsAppInbox.Progress> progress = new ArrayList<>();
    for (JsonNode entry : root.path("entry")) {
      for (JsonNode change : entry.path("changes")) {
        JsonNode value = change.path("value");
        if (!phoneNumberId.equals(value.path("metadata").path("phone_number_id").asText())) {
          continue;
        }
        Map<String, String> names = names(value.path("contacts"));
        if (ON_PHONE.equals(change.path("field").asText())) {
          for (JsonNode m : value.path("message_echoes")) {
            message(m, "to", phoneNumberId, names, written);
          }
        }
        if (!"messages".equals(change.path("field").asText())) {
          continue;
        }
        for (JsonNode m : value.path("messages")) {
          message(m, "from", phoneNumberId, names, messages);
        }
        for (JsonNode s : value.path("statuses")) {
          String id = text(s, "id");
          if (id != null) {
            JsonNode error = s.path("errors").path(0);
            Integer code = error.hasNonNull("code") ? error.get("code").asInt() : null;
            progress.add(
                new WhatsAppInbox.Progress(
                    id,
                    text(s, "biz_opaque_callback_data"),
                    s.path("status").asText(""),
                    code,
                    code == null ? null : WhatsAppErrors.explain(code),
                    time(s)));
          }
        }
      }
    }
    return new Contents(messages, written, progress);
  }

  /**
   * Each person's own WhatsApp name, by number and by Meta's id: a call may hold several people.
   */
  private static Map<String, String> names(JsonNode contacts) {
    Map<String, String> names = new HashMap<>();
    for (JsonNode c : contacts) {
      String name = text(c.path("profile"), "name");
      if (name != null) {
        for (String key : new String[] {text(c, "wa_id"), text(c, "user_id")}) {
          if (key != null) {
            names.put(key, cut(name, 200));
          }
        }
      }
    }
    return names;
  }

  /** {@code person} is where the customer stands: "from", or "to" when staff wrote. */
  private static void message(
      JsonNode m,
      String person,
      String number,
      Map<String, String> names,
      List<WhatsAppInbox.Incoming> out) {
    String id = text(m, "id");
    String type = m.path("type").asText("unknown");
    String phone = text(m, person);
    String user = text(m, person + "_user_id");
    // A group's messages belong to no single customer.
    if (id == null || NOT_WRITTEN.contains(type) || m.hasNonNull("group_id")) {
      return;
    }
    if (phone == null && user == null) {
      return;
    }
    String name = user == null ? null : names.get(user);
    if (name == null && phone != null) {
      name = names.get(phone);
    }
    out.add(
        new WhatsAppInbox.Incoming(
            number,
            phone,
            user,
            name,
            id,
            cut(type, 20),
            words(m, type, "to".equals(person)),
            repliesTo(m, type),
            time(m),
            file(m, type)));
  }

  /** The message it answers, changes or deletes. */
  private static String repliesTo(JsonNode m, String type) {
    String changed = text(m.path(type), "original_message_id");
    return changed != null ? changed : text(m.path("context"), "id");
  }

  /** The kinds whose file is kept; a sticker is only named. */
  private static final Set<String> WITH_FILE = Set.of("image", "audio", "video", "document");

  private static WhatsAppInbox.Attached file(JsonNode m, String type) {
    JsonNode part = m.path(type);
    String id = text(part, "id");
    if (!WITH_FILE.contains(type) || id == null || !id.matches("[0-9A-Za-z_-]{1,64}")) {
      return null;
    }
    String mime = text(part, "mime_type");
    String name = text(part, "filename");
    return new WhatsAppInbox.Attached(
        id, mime == null ? null : cut(mime, 120), name == null ? null : cut(name, 255));
  }

  /** What staff read in lists and the timeline; the chat shows the file itself. */
  static String words(JsonNode m, String type, boolean ours) {
    JsonNode part = m.path(type);
    String caption = text(part, "caption");
    String words =
        switch (type) {
          case "text" -> text(part, "body");
          case "button" -> text(part, "text");
          case "interactive" -> {
            String title = text(part.path("button_reply"), "title");
            yield title != null ? title : text(part.path("list_reply"), "title");
          }
          case "reaction" -> {
            String emoji = text(part, "emoji");
            yield emoji == null ? "Took a reaction back" : "Reacted " + emoji;
          }
          case "image" -> named("Photo", caption);
          case "video" -> named("Video", caption);
          case "audio" -> part.path("voice").asBoolean() ? "[Voice note]" : "[Audio]";
          case "sticker" -> "[Sticker]";
          case "document" -> {
            String file = text(part, "filename");
            yield named(file == null ? "Document" : "Document: " + file, caption);
          }
          case "location" -> {
            String place = text(part, "name");
            String at = part.path("latitude").asText() + ", " + part.path("longitude").asText();
            yield "[Location] " + (place == null ? at : place + " (" + at + ")");
          }
          case "contacts" -> {
            String who = text(part.path(0).path("name"), "formatted_name");
            yield who == null ? "[Contact card]" : "[Contact card] " + who;
          }
            // Both stay readable: the message as it was, and that it was changed or deleted.
          case "edit" -> edited(part.path("message"));
          case "revoke" -> "[Deleted a message]";
          default -> null;
        };
    if (words != null) {
      return words;
    }
    return "[A kind of message Cargem cannot show. "
        + (ours ? "It is in WhatsApp on the phone.]" : "Ask the customer to send it as text.]");
  }

  /** Meta sends the whole message again, with its new text or caption. */
  private static String edited(JsonNode message) {
    JsonNode part = message.path(message.path("type").asText(""));
    String now = text(part, "body") != null ? text(part, "body") : text(part, "caption");
    return now == null ? "[Changed a message]" : "[Changed a message] " + now;
  }

  private static String named(String what, String caption) {
    return caption == null ? "[" + what + "]" : "[" + what + "] " + caption;
  }

  private static Instant time(JsonNode node) {
    long seconds = node.path("timestamp").asLong(0);
    return seconds <= 0 ? null : Instant.ofEpochSecond(seconds);
  }

  /** The text without NUL, which the database refuses; null when blank. */
  private static String text(JsonNode node, String field) {
    String value = node.path(field).asText("").replace("\0", "");
    return value.isBlank() ? null : value;
  }

  private static String cut(String value, int max) {
    return value.length() > max ? value.substring(0, max) : value;
  }
}
