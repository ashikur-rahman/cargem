package com.cargem.integration.internal.whatsapp;

import com.cargem.crm.api.WhatsAppGateway;
import com.cargem.crm.api.WhatsAppKeptCalls;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Erases messages from the saved calls; the rows and their hashes stay, so none arrives twice. */
@Component
class WhatsAppKeptCallsStore implements WhatsAppKeptCalls {

  private record Call(long id, String body) {}

  private final JdbcTemplate jdbc;
  private final ObjectMapper json;

  WhatsAppKeptCallsStore(JdbcTemplate jdbc, ObjectMapper json) {
    this.jdbc = jdbc;
    this.json = json;
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void forget(
      long dealershipId,
      WhatsAppGateway.Recipient person,
      Collection<String> messageIds,
      Instant since) {
    Set<String> ids = new HashSet<>(messageIds);
    // Never empty: strpos finds an empty text everywhere.
    String phone = person.phone() == null ? person.userId() : person.phone().replace("+", "");
    String user = person.userId() == null ? phone : person.userId();
    List<Call> calls =
        jdbc.query(
            "SELECT id, body FROM whatsapp_webhook_events WHERE dealership_id = ?"
                + " AND received_at >= ? AND (strpos(body, ?) > 0 OR strpos(body, ?) > 0)",
            (rs, i) -> new Call(rs.getLong(1), rs.getString(2)),
            dealershipId,
            Timestamp.from(since.minus(Duration.ofHours(1))),
            phone,
            user);
    for (Call call : calls) {
      String left = without(call.body(), ids);
      if (left != null) {
        jdbc.update("UPDATE whatsapp_webhook_events SET body = ? WHERE id = ?", left, call.id());
      }
    }
  }

  /** The call without these messages; null when it has none of them. */
  private String without(String body, Set<String> ids) {
    try {
      JsonNode root = json.readTree(body);
      boolean changed = false;
      for (JsonNode entry : root.path("entry")) {
        for (JsonNode change : entry.path("changes")) {
          if (change.path("value") instanceof ObjectNode value) {
            changed |= clear(value, ids);
          }
        }
      }
      return changed ? json.writeValueAsString(root) : null;
    } catch (JsonProcessingException ex) {
      return null;
    }
  }

  private static boolean clear(ObjectNode value, Set<String> ids) {
    boolean changed = false;
    Set<String> others = new HashSet<>();
    for (String list : List.of("messages", "message_echoes", "statuses")) {
      if (value.path(list) instanceof ArrayNode items) {
        for (Iterator<JsonNode> it = items.iterator(); it.hasNext(); ) {
          JsonNode item = it.next();
          if (ids.contains(item.path("id").asText())) {
            it.remove();
            changed = true;
          } else {
            for (String who :
                List.of(
                    "from",
                    "from_user_id",
                    "to",
                    "to_user_id",
                    "recipient_id",
                    "recipient_user_id")) {
              others.add(item.path(who).asText(""));
            }
          }
        }
      }
    }
    if (changed && value.path("contacts") instanceof ArrayNode contacts) {
      for (Iterator<JsonNode> it = contacts.iterator(); it.hasNext(); ) {
        JsonNode contact = it.next();
        String phone = contact.path("wa_id").asText("");
        String user = contact.path("user_id").asText("");
        if (!(others.contains(phone) && !phone.isEmpty())
            && !(others.contains(user) && !user.isEmpty())) {
          it.remove();
        }
      }
    }
    return changed;
  }
}
