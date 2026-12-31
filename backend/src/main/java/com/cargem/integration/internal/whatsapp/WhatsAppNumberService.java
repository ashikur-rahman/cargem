package com.cargem.integration.internal.whatsapp;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.identity.api.IdentityPort;
import com.cargem.integration.api.WhatsAppDtos.WhatsAppNumber;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Cargem's own number at Meta (ADR-161): what is still missing there, in words, and doing it. No
 * transaction is open while Meta answers, and the PIN is neither kept nor logged.
 */
@Service
public class WhatsAppNumberService {

  private static final Logger log = LoggerFactory.getLogger(WhatsAppNumberService.class);

  /** Remarks about calls by telephone, which Cargem does not make over WhatsApp. */
  private static final int CALLS_FROM = 138000;

  private static final int CALLS_TO = 138999;

  private static final String ON_PHONE =
      "This number is also in WhatsApp Business on a phone, so Meta does not let Cargem connect it.";

  private final WhatsAppSettings settings;
  private final WhatsAppDealership dealership;
  private final WhatsAppCloudApi api;
  private final IdentityPort identity;
  private final AuditPort audit;
  private final ObjectMapper json;

  public WhatsAppNumberService(
      WhatsAppSettings settings,
      WhatsAppDealership dealership,
      WhatsAppCloudApi api,
      IdentityPort identity,
      AuditPort audit,
      ObjectMapper json) {
    this.settings = settings;
    this.dealership = dealership;
    this.api = api;
    this.identity = identity;
    this.audit = audit;
    this.json = json;
  }

  /** EP-WA-013. */
  public WhatsAppNumber look() {
    requireOurs();
    List<String> missing = settings.missingForSending();
    if (!missing.isEmpty()) {
      return problem("The server is missing " + String.join(", ", missing) + ".");
    }
    try {
      WhatsAppCloudApi.Answer number =
          api.call(
              "GET",
              "/"
                  + settings.phoneNumberId()
                  + "?fields=display_phone_number,verified_name,status,quality_rating,health_status",
              null);
      if (!number.ok()) {
        return problem(refused("asking about the number", number));
      }
      WhatsAppCloudApi.Answer apps =
          api.call("GET", "/" + settings.accountId() + "/subscribed_apps", null);
      if (!apps.ok()) {
        return problem(refused("asking about the account", apps));
      }
      JsonNode health = number.body().path("health_status").path("entities");
      boolean connected = "CONNECTED".equals(number.body().path("status").asText());
      if (connected) {
        api.numberWorks();
      }
      boolean onPhone = maybe("is_on_biz_app").path("is_on_biz_app").asBoolean();
      // A number on a phone gets its name there, whatever was asked for here.
      JsonNode change = onPhone ? json.nullNode() : maybe("new_display_name,new_name_status");
      return new WhatsAppNumber(
          null,
          text(number.body(), "display_phone_number"),
          text(number.body(), "verified_name"),
          text(change, "new_display_name"),
          text(change, "new_name_status"),
          connected,
          delivers(apps.body().path("data"), app(health)),
          onPhone,
          onPhone ? phoneMessages(app(health)) : null,
          text(number.body(), "quality_rating"),
          remarks(health));
    } catch (IOException ex) {
      return problem("Meta could not be reached. Try again in a minute.");
    }
  }

  /** What not every account may read is asked for by itself, so the rest still shows without it. */
  private JsonNode maybe(String fields) throws IOException {
    WhatsAppCloudApi.Answer answer =
        api.call("GET", "/" + settings.phoneNumberId() + "?fields=" + fields, null);
    return answer.ok() ? answer.body() : json.nullNode();
  }

  /**
   * EP-WA-014: does what is still missing, and says how the number stands then. {@code again}
   * connects a number that is connected: only then do customers see a name Meta has approved.
   */
  public WhatsAppNumber connect(String pin, boolean again) {
    WhatsAppNumber now = look();
    if (now.problem() != null) {
      throw invalid(now.problem());
    }
    boolean register = again || !now.connected();
    if (register) {
      if (now.onPhone()) {
        throw invalid(ON_PHONE);
      }
      if (pin == null || !pin.matches("\\d{6}")) {
        throw invalid("Choose a PIN of six digits.");
      }
      if (now.connected()) {
        replacePin(pin);
      }
      ask(
          "/" + settings.phoneNumberId() + "/register",
          json.createObjectNode().put("messaging_product", "whatsapp").put("pin", pin),
          "connecting the number");
    }
    if (!now.delivering()) {
      ask("/" + settings.accountId() + "/subscribed_apps", null, "subscribing to the account");
    }
    if (register || !now.delivering()) {
      audit.record(
          AuditAction.WHATSAPP_NUMBER_CONNECTED,
          "INTEGRATION_CONNECTOR",
          null,
          null,
          WhatsAppWebhookService.CONNECTOR,
          null);
    }
    return look();
  }

  /**
   * A number connected on Meta's own page has a PIN nobody was told, and Meta wants the one it has.
   * If Meta does not take the new one, connecting says why.
   */
  private void replacePin(String pin) {
    try {
      WhatsAppCloudApi.Answer answer =
          api.call("POST", "/" + settings.phoneNumberId(), json.createObjectNode().put("pin", pin));
      if (!answer.ok()) {
        log.warn(
            "WhatsApp: replacing the PIN got HTTP {}, Meta's error {}",
            answer.status(),
            answer.error());
      }
    } catch (IOException ex) {
      throw invalid("Meta did not answer. Try again in a minute.");
    }
  }

  private void ask(String path, JsonNode body, String what) {
    WhatsAppCloudApi.Answer answer;
    try {
      answer = api.call("POST", path, body);
    } catch (IOException ex) {
      throw invalid("Meta did not answer. Check again in a minute whether it is connected.");
    }
    if (!answer.ok()) {
      String why = refused(what, answer);
      // Meta calls a number in WhatsApp Business on a phone an "SMB" one.
      boolean onPhone = answer.body().at("/error/message").asText("").contains("SMB");
      throw invalid(onPhone ? ON_PHONE : why);
    }
  }

  private static String refused(String what, WhatsAppCloudApi.Answer answer) {
    log.warn("WhatsApp: {} got HTTP {}, Meta's error {}", what, answer.status(), answer.error());
    return WhatsAppErrors.aboutTheNumber(answer.error());
  }

  /** Our app at Meta, which is the one the access token is from; null when Meta does not say. */
  private static String app(JsonNode health) {
    for (JsonNode entity : health) {
      if ("APP".equals(entity.path("entity_type").asText())) {
        return text(entity, "id");
      }
    }
    return null;
  }

  /**
   * Whether Meta passes on what staff write on the phone (ADR-165), which somebody has to switch on
   * for the app; null when Meta does not say.
   */
  private Boolean phoneMessages(String app) throws IOException {
    if (app == null || !app.matches("\\d{1,30}")) {
      return null;
    }
    WhatsAppCloudApi.Answer answer = api.readAsApp(app, "/" + app + "/subscriptions");
    if (!answer.ok()) {
      log.info(
          "WhatsApp: asking what Meta passes on got HTTP {}, Meta's error {}",
          answer.status(),
          answer.error());
      return null;
    }
    for (JsonNode about : answer.body().path("data")) {
      if (WhatsAppWebhookService.ACCOUNT_OBJECT.equals(about.path("object").asText())) {
        for (JsonNode field : about.path("fields")) {
          if (WhatsAppEventReader.ON_PHONE.equals(field.path("name").asText())) {
            return true;
          }
        }
        return false;
      }
    }
    return null;
  }

  /** Whether the account's messages go to our app. */
  private static boolean delivers(JsonNode apps, String ours) {
    for (JsonNode app : apps) {
      if (ours == null || ours.equals(text(app.path("whatsapp_business_api_data"), "id"))) {
        return true;
      }
    }
    return false;
  }

  private static List<String> remarks(JsonNode health) {
    List<String> remarks = new ArrayList<>();
    for (JsonNode entity : health) {
      if ("AVAILABLE".equals(entity.path("can_send_message").asText())) {
        continue;
      }
      entity.path("additional_info").forEach(info -> add(remarks, info.asText("")));
      for (JsonNode error : entity.path("errors")) {
        int code = error.path("error_code").asInt();
        if (code < CALLS_FROM || code > CALLS_TO) {
          add(
              remarks,
              (error.path("error_description").asText("")
                      + " "
                      + error.path("possible_solution").asText(""))
                  .strip());
        }
      }
    }
    return remarks;
  }

  private static void add(List<String> remarks, String text) {
    if (!text.isBlank() && !remarks.contains(text)) {
      remarks.add(text);
    }
  }

  private static String text(JsonNode node, String field) {
    String value = node.path(field).asText("");
    return value.isBlank() ? null : value;
  }

  private void requireOurs() {
    Optional<Long> mine = identity.currentUser().map(IdentityPort.CurrentUser::dealershipId);
    if (mine.isEmpty() || !mine.equals(dealership.id())) {
      throw new DomainException(ErrorCode.NOT_FOUND);
    }
  }

  private static WhatsAppNumber problem(String text) {
    return new WhatsAppNumber(
        text, null, null, null, null, false, false, false, null, null, List.of());
  }

  private static DomainException invalid(String text) {
    return new DomainException(ErrorCode.VALIDATION_FAILED, text);
  }
}
