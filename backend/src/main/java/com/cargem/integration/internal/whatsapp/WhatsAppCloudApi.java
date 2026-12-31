package com.cargem.integration.internal.whatsapp;

import com.cargem.crm.api.WhatsAppGateway;
import com.cargem.platform.api.tenancy.CurrentDealership;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Meta's WhatsApp Cloud API over the JDK's own client (ADR-161). The access token goes only into
 * the Authorization header. The log gets a status and Meta's error code, never a body, a phone
 * number or the token.
 */
@Component
public class WhatsAppCloudApi implements WhatsAppGateway {

  private static final Logger log = LoggerFactory.getLogger(WhatsAppCloudApi.class);
  private static final Duration TIMEOUT = Duration.ofSeconds(15);
  private static final Duration TEMPLATES_KEPT = Duration.ofMinutes(5);
  private static final Duration TEMPLATES_RETRY = Duration.ofSeconds(20);
  private static final int MAX_ANSWER = 2 * 1024 * 1024;

  /** As much as Cargem keeps of any file. */
  private static final int MAX_FILE = 20 * 1024 * 1024;

  private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{([^{}]+)}}");

  /** Meta's words for a number that neither sends nor receives. */
  private static final Set<String> NOT_CONNECTED =
      Set.of("DISCONNECTED", "PENDING", "UNVERIFIED", "MIGRATED", "BANNED", "DELETED");

  /** Meta's answer; {@code body} is JSON null when it was none. */
  record Answer(int status, JsonNode body) {
    boolean ok() {
      return status / 100 == 2;
    }

    /** Meta's error code, or -1. */
    int error() {
      return body.path("error").path("code").asInt(-1);
    }
  }

  private final WhatsAppSettings settings;
  private final WhatsAppDealership dealership;
  private final ObjectMapper json;
  private final Clock clock;
  private final HttpClient http =
      HttpClient.newBuilder()
          .connectTimeout(Duration.ofSeconds(5))
          .followRedirects(HttpClient.Redirect.NEVER)
          .build();

  /** Null until Meta gave them once. */
  private List<Template> templates;

  private Instant askTemplatesAt = Instant.EPOCH;
  private volatile Instant accessRefusedAt;
  private volatile Instant disconnectedAt;
  private volatile boolean seenOnCloudApi;

  public WhatsAppCloudApi(
      WhatsAppSettings settings, WhatsAppDealership dealership, ObjectMapper json, Clock clock) {
    this.settings = settings;
    this.dealership = dealership;
    this.json = json;
    this.clock = clock;
  }

  private boolean ours() {
    Optional<Long> id = dealership.id();
    return id.isPresent()
        && CurrentDealership.get().isPresent()
        && CurrentDealership.get().getAsLong() == id.get();
  }

  @Override
  public String phoneNumberId() {
    return settings.phoneNumberId().isEmpty() || !ours() ? null : settings.phoneNumberId();
  }

  @Override
  public boolean sending() {
    return settings.sending() && ours();
  }

  @Override
  public Instant accessRefusedAt() {
    return ours() ? accessRefusedAt : null;
  }

  @Override
  public Instant disconnectedAt() {
    return ours() ? disconnectedAt : null;
  }

  /**
   * Asks Meta whether the number still works. One that is on a phone too (ADR-165) is cut off when
   * that phone is not used for two weeks, and nobody would notice: no messages look like a quiet
   * day.
   */
  @Scheduled(
      initialDelayString = "${cargem.integration.whatsapp.watch-initial-delay:PT1M}",
      fixedDelayString = "${cargem.integration.whatsapp.watch-interval:PT1H}")
  public void watchNumber() {
    if (!settings.receiving() || !settings.canAskMeta()) {
      return;
    }
    try {
      Answer number = call("GET", "/" + settings.phoneNumberId() + "?fields=status", null);
      // 33: Meta no longer knows the number, or no longer shows it to us.
      boolean gone = number.body().at("/error/error_subcode").asInt() == 33;
      if (!number.ok() && !gone) {
        return;
      }
      String status = gone ? "gone" : number.body().path("status").asText("unknown");
      if (!gone && !NOT_CONNECTED.contains(status) && !takenElsewhere()) {
        disconnectedAt = null;
      } else if (disconnectedAt == null) {
        disconnectedAt = clock.instant();
        log.error("WhatsApp: Cargem's number is not connected any more ({})", status);
      }
    } catch (IOException ex) {
      log.info("WhatsApp: Meta could not be asked about the number");
    }
  }

  /** Somebody looked, and the number works: the warning ends without waiting for the next hour. */
  void numberWorks() {
    disconnectedAt = null;
  }

  /** Not every account may read this, so it is asked for by itself, and only a change is news. */
  private boolean takenElsewhere() throws IOException {
    Answer number = call("GET", "/" + settings.phoneNumberId() + "?fields=platform_type", null);
    String platform = number.ok() ? number.body().path("platform_type").asText("") : "";
    seenOnCloudApi |= "CLOUD_API".equals(platform);
    return seenOnCloudApi && !platform.isEmpty() && !"CLOUD_API".equals(platform);
  }

  @Override
  public boolean mayWriteTo(Recipient to) {
    return settings.allowedRecipients().isEmpty()
        || (to.phone() != null
            && settings.allowedRecipients().contains(to.phone().replaceAll("[^0-9]", "")));
  }

  @Override
  public Sent sendText(Recipient to, String text, String clientRef) {
    ObjectNode message = message(to, "text", clientRef);
    message.putObject("text").put("preview_url", false).put("body", text);
    return send(to, message);
  }

  @Override
  public Sent sendTemplate(Recipient to, Template template, List<Value> values, String clientRef) {
    ObjectNode message = message(to, "template", clientRef);
    ObjectNode body = message.putObject("template");
    body.put("name", template.name());
    body.putObject("language").put("code", template.language());
    if (!values.isEmpty()) {
      ObjectNode component = body.putArray("components").addObject().put("type", "body");
      ArrayNode parameters = component.putArray("parameters");
      for (Value value : values) {
        ObjectNode parameter = parameters.addObject().put("type", "text");
        if (template.named()) {
          parameter.put("parameter_name", value.name());
        }
        parameter.put("text", value.text());
      }
    }
    return send(to, message);
  }

  private ObjectNode message(Recipient to, String type, String clientRef) {
    ObjectNode message = json.createObjectNode();
    message.put("messaging_product", "whatsapp").put("recipient_type", "individual");
    if (to.phone() != null) {
      message.put("to", to.phone().replace("+", ""));
    } else {
      message.put("recipient", to.userId());
    }
    // Meta repeats this in every status, so a status finds its message even without Meta's id.
    return message.put("type", type).put("biz_opaque_callback_data", clientRef);
  }

  private Sent send(Recipient to, ObjectNode message) {
    if (!sending() || !mayWriteTo(to)) {
      return new Sent(Outcome.REFUSED, null, null, "Sending on WhatsApp is switched off");
    }
    for (int attempt = 1; ; attempt++) {
      Answer answer;
      try {
        answer = call("POST", "/" + settings.phoneNumberId() + "/messages", message);
      } catch (HttpConnectTimeoutException | java.net.ConnectException ex) {
        return new Sent(
            Outcome.REFUSED, null, null, "WhatsApp could not be reached. Try again in a minute.");
      } catch (IOException ex) {
        return new Sent(Outcome.UNCONFIRMED, null, null, null);
      }
      String id = answer.body().path("messages").path(0).path("id").asText("");
      if (answer.ok() && !id.isBlank()) {
        return new Sent(Outcome.ACCEPTED, id, null, null);
      }
      JsonNode error = answer.body().path("error");
      if (!error.hasNonNull("code")) {
        // No answer Meta would write itself: a proxy's page, or a fault half way.
        log.warn("WhatsApp: sending got HTTP {} without Meta's answer", answer.status());
        return new Sent(Outcome.UNCONFIRMED, null, null, null);
      }
      int code = error.path("code").asInt();
      log.warn("WhatsApp: sending was refused, HTTP {}, Meta's error {}", answer.status(), code);
      if (!WhatsAppErrors.SLOW_DOWN.contains(code) || attempt == 3) {
        return new Sent(Outcome.REFUSED, null, code, WhatsAppErrors.explain(code));
      }
      try {
        Thread.sleep(attempt * 1000L);
      } catch (InterruptedException ex) {
        Thread.currentThread().interrupt();
        return new Sent(Outcome.REFUSED, null, code, WhatsAppErrors.explain(code));
      }
    }
  }

  @Override
  public boolean canFetch() {
    return settings.canAskMeta() && ours();
  }

  @Override
  public Fetched fetch(String mediaId) {
    Fetched notNow = new Fetched(Fetch.NOT_NOW, null);
    if (!canFetch() || !mediaId.matches("[0-9A-Za-z_-]{1,64}")) {
      return notNow;
    }
    try {
      // The address Meta gives for the file works for five minutes.
      Answer about =
          call("GET", "/" + mediaId + "?phone_number_id=" + settings.phoneNumberId(), null);
      if (!about.ok()) {
        log.warn(
            "WhatsApp: a file could not be read, HTTP {}, Meta's error {}",
            about.status(),
            about.error());
        return notNow;
      }
      if (about.body().path("file_size").asLong(0) > MAX_FILE) {
        return new Fetched(Fetch.TOO_LARGE, null);
      }
      URI address = URI.create(about.body().path("url").asText(""));
      if (!isMetas(address)) {
        log.warn("WhatsApp: a file is at an address that is not Meta's; it is not fetched");
        return notNow;
      }
      HttpResponse<InputStream> response =
          http.send(
              HttpRequest.newBuilder(address)
                  .timeout(Duration.ofSeconds(60))
                  .header("Authorization", "Bearer " + settings.accessToken())
                  .build(),
              HttpResponse.BodyHandlers.ofInputStream());
      try (InputStream in = response.body()) {
        if (response.statusCode() != 200) {
          log.warn("WhatsApp: a file could not be read, HTTP {}", response.statusCode());
          return notNow;
        }
        byte[] content = in.readNBytes(MAX_FILE + 1);
        return content.length > MAX_FILE
            ? new Fetched(Fetch.TOO_LARGE, null)
            : new Fetched(Fetch.FETCHED, content);
      }
    } catch (InterruptedException ex) {
      Thread.currentThread().interrupt();
      return notNow;
    } catch (IOException | IllegalArgumentException ex) {
      log.warn("WhatsApp: a file could not be read: {}", ex.getClass().getSimpleName());
      return notNow;
    }
  }

  /** The access token goes to Meta and nobody else, whatever address a file is said to have. */
  private boolean isMetas(URI address) {
    URI graph = URI.create(settings.graphUrl());
    if (address.getHost() == null) {
      return false;
    }
    if (address.getHost().equals(graph.getHost()) && address.getPort() == graph.getPort()) {
      return address.getScheme().equals(graph.getScheme());
    }
    return "https".equals(address.getScheme())
        && address.getPort() == -1
        && address.getHost().matches("([a-z0-9-]+\\.)+(fbsbx|facebook|fbcdn|whatsapp)\\.(com|net)");
  }

  @Override
  public void markRead(String messageId) {
    if (!sending()) {
      return;
    }
    ObjectNode body = json.createObjectNode();
    body.put("messaging_product", "whatsapp").put("status", "read").put("message_id", messageId);
    try {
      Answer answer = call("POST", "/" + settings.phoneNumberId() + "/messages", body);
      if (!answer.ok()) {
        log.info("WhatsApp: a read receipt got HTTP {}", answer.status());
      }
    } catch (IOException ex) {
      log.info("WhatsApp: a read receipt did not reach Meta");
    }
  }

  @Override
  public Blocking block(Recipient person, boolean blocked) {
    if (!sending() || !mayWriteTo(person)) {
      return new Blocking(Block.OFF, "This server does not tell WhatsApp whom to block.");
    }
    ObjectNode body = json.createObjectNode().put("messaging_product", "whatsapp");
    ObjectNode user = body.putArray("block_users").addObject();
    if (person.phone() != null) {
      user.put("user", person.phone());
    } else {
      user.put("user_id", person.userId());
    }
    try {
      Answer answer =
          call(blocked ? "POST" : "DELETE", "/" + settings.phoneNumberId() + "/block_users", body);
      JsonNode people = answer.body().path("block_users");
      if (answer.ok() && !people.path(blocked ? "added_users" : "removed_users").isEmpty()) {
        return new Blocking(Block.DONE, null);
      }
      int code = people.at("/failed_users/0/errors/0/code").asInt(answer.error());
      log.warn(
          "WhatsApp: {} somebody was refused, HTTP {}, Meta's error {}",
          blocked ? "blocking" : "unblocking",
          answer.status(),
          code);
      return new Blocking(
          WhatsAppErrors.mayBlockLater(code) ? Block.NOT_NOW : Block.REFUSED,
          WhatsAppErrors.aboutBlocking(code));
    } catch (IOException ex) {
      log.warn("WhatsApp: Meta could not be asked to block or unblock somebody");
      return new Blocking(Block.NOT_NOW, "WhatsApp could not be reached.");
    }
  }

  @Override
  public synchronized Optional<List<Template>> templates() {
    if (!sending()) {
      return Optional.of(List.of());
    }
    if (!clock.instant().isBefore(askTemplatesAt)) {
      List<Template> found = askForTemplates();
      if (found != null) {
        templates = found;
      }
      askTemplatesAt = clock.instant().plus(found == null ? TEMPLATES_RETRY : TEMPLATES_KEPT);
    }
    return Optional.ofNullable(templates);
  }

  private List<Template> askForTemplates() {
    try {
      Answer answer =
          call(
              "GET",
              "/"
                  + settings.accountId()
                  + "/message_templates?status=APPROVED&limit=200"
                  + "&fields=name,language,category,status,components,parameter_format",
              null);
      if (!answer.ok()) {
        log.warn("WhatsApp: the templates could not be read, HTTP {}", answer.status());
        return null;
      }
      List<Template> found = new ArrayList<>();
      for (JsonNode node : answer.body().path("data")) {
        template(node).ifPresent(found::add);
      }
      return List.copyOf(found);
    } catch (IOException ex) {
      log.warn("WhatsApp: the templates could not be read");
      return null;
    }
  }

  /** Empty for a template with a picture, or with a placeholder outside its text. */
  static Optional<Template> template(JsonNode node) {
    if (!"APPROVED".equals(node.path("status").asText())
        || "AUTHENTICATION".equals(node.path("category").asText())) {
      return Optional.empty();
    }
    String header = null;
    String body = null;
    String footer = null;
    for (JsonNode c : node.path("components")) {
      String text = c.path("text").asText("");
      switch (c.path("type").asText()) {
        case "HEADER" -> {
          if (!"TEXT".equals(c.path("format").asText()) || PLACEHOLDER.matcher(text).find()) {
            return Optional.empty();
          }
          header = text;
        }
        case "BODY" -> body = text;
        case "FOOTER" -> footer = text;
        case "BUTTONS" -> {
          for (JsonNode button : c.path("buttons")) {
            String type = button.path("type").asText();
            boolean plain =
                "QUICK_REPLY".equals(type)
                    || "PHONE_NUMBER".equals(type)
                    || ("URL".equals(type)
                        && !PLACEHOLDER.matcher(button.path("url").asText()).find());
            if (!plain) {
              return Optional.empty();
            }
          }
        }
        default -> {
          return Optional.empty();
        }
      }
    }
    if (body == null || body.isBlank()) {
      return Optional.empty();
    }
    Set<String> placeholders = new LinkedHashSet<>();
    Matcher m = PLACEHOLDER.matcher(body);
    while (m.find()) {
      placeholders.add(m.group(1).trim());
    }
    boolean named = "NAMED".equalsIgnoreCase(node.path("parameter_format").asText());
    List<String> order = new ArrayList<>(placeholders);
    if (!named) {
      if (order.stream().anyMatch(p -> !p.matches("\\d{1,3}"))) {
        return Optional.empty();
      }
      // Meta fills {{1}}, {{2}} by position, whatever order the text uses them in.
      order.sort(java.util.Comparator.comparingInt(Integer::parseInt));
    }
    return Optional.of(
        new Template(
            node.path("name").asText(),
            node.path("language").asText(),
            node.path("category").asText(),
            header,
            body,
            footer,
            List.copyOf(order),
            named));
  }

  /** A call to the Graph API; its log line is the caller's. */
  Answer call(String method, String path, JsonNode body) throws IOException {
    Answer answer = ask(method, path, body, settings.accessToken());
    noteAccess(answer);
    return answer;
  }

  /** What Meta passes on is the app's own affair: it asks for the app's id and secret instead. */
  Answer readAsApp(String appId, String path) throws IOException {
    String secret = new String(settings.appSecret(), StandardCharsets.UTF_8);
    return ask("GET", path, null, appId + "|" + secret);
  }

  private Answer ask(String method, String path, JsonNode body, String token) throws IOException {
    HttpRequest.Builder request =
        HttpRequest.newBuilder(URI.create(settings.graphUrl() + path))
            .timeout(TIMEOUT)
            .header("Authorization", "Bearer " + token)
            .header("Accept", "application/json");
    if (body == null) {
      request.method(method, HttpRequest.BodyPublishers.noBody());
    } else {
      request
          .header("Content-Type", "application/json")
          .method(
              method, HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8));
    }
    try {
      HttpResponse<InputStream> response =
          http.send(request.build(), HttpResponse.BodyHandlers.ofInputStream());
      try (InputStream in = response.body()) {
        byte[] bytes = in.readNBytes(MAX_ANSWER);
        JsonNode parsed;
        try {
          parsed = json.readTree(bytes);
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
          parsed = null;
        }
        return new Answer(response.statusCode(), parsed == null ? json.nullNode() : parsed);
      }
    } catch (InterruptedException ex) {
      Thread.currentThread().interrupt();
      throw new IOException("interrupted", ex);
    }
  }

  /** Remembers a refused token until Meta accepts something again. */
  private void noteAccess(Answer answer) {
    if (answer.ok()) {
      accessRefusedAt = null;
    } else if (accessRefusedAt == null
        && answer.body().path("error").hasNonNull("code")
        && WhatsAppErrors.isAboutAccess(answer.error())) {
      accessRefusedAt = clock.instant();
      log.error("WhatsApp: Meta refuses Cargem's access token");
    }
  }
}
