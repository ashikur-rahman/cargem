package com.cargem.integration.internal.gateway.autotrader;

import com.cargem.integration.internal.gateway.LeadProvider;
import com.cargem.integration.internal.gateway.NormalisedEnquiry;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.stereotype.Component;

/**
 * Autotrader Deal Sync, pulled (ADR-132): every deal submitted within the look-back window, for
 * each configured advertiser. A deal's key is its {@code dealId} and its version its {@code
 * lastUpdated}, so a deal becomes a lead once and each later change is noted on that lead.
 *
 * <p>The deal gives the customer's name, email and phone, the reservation, price, appointment and
 * buying signals; the stock item gives the registration and vehicle; the messages thread gives what
 * the customer wrote. Autotrader gives no postcode.
 */
@Component
public class AutotraderDealsProvider implements LeadProvider {

  public static final String CODE = "AUTOTRADER_DEALS";
  static final String PROVIDER = "AUTOTRADER";
  static final String SOURCE = "AUTOTRADER";

  private static final ZoneId LONDON = ZoneId.of("Europe/London");
  private static final DateTimeFormatter WHEN =
      DateTimeFormatter.ofPattern("d MMM yyyy HH:mm", Locale.UK).withZone(LONDON);

  private final AutotraderSettings settings;
  private final AutotraderClient client;
  private final ObjectMapper json;
  private final Clock clock;

  public AutotraderDealsProvider(
      AutotraderSettings settings, AutotraderClient client, ObjectMapper json, Clock clock) {
    this.settings = settings;
    this.client = client;
    this.json = json;
    this.clock = clock;
  }

  @Override
  public String code() {
    return CODE;
  }

  @Override
  public String provider() {
    return PROVIDER;
  }

  @Override
  public String mode() {
    return "PULL";
  }

  @Override
  public String environment() {
    return settings.environment();
  }

  @Override
  public List<String> missingSettings() {
    return settings.missingSettings();
  }

  @Override
  public boolean scheduledPolling() {
    return settings.pollEnabled();
  }

  @Override
  public Duration pollInterval() {
    return settings.pollInterval();
  }

  @Override
  public String dealershipCode() {
    return settings.dealershipCode();
  }

  @Override
  public String credentialRef() {
    return "env:AUTOTRADER_API_SECRET";
  }

  @Override
  public List<Listed> list() throws ProviderException {
    LocalDate from = LocalDate.now(clock.withZone(LONDON)).minus(settings.lookback());
    List<Listed> found = new ArrayList<>();
    for (String advertiser : settings.advertisers().keySet()) {
      int seen = 0;
      for (int page = 1; page <= settings.maxPages(); page++) {
        JsonNode body = client.deals(advertiser, from, page, settings.pageSize());
        JsonNode results = body.path("results");
        if (!results.isArray() || results.isEmpty()) {
          break;
        }
        for (JsonNode deal : results) {
          String id = deal.path("dealId").asText("");
          if (id.isBlank()) {
            continue;
          }
          String version = text(deal, "lastUpdated");
          found.add(
              new Listed(
                  "autotrader:deal:" + id,
                  version != null ? version : Objects.toString(text(deal, "created"), "0"),
                  deal));
        }
        seen += results.size();
        if (seen >= body.path("totalResults").asInt(0)) {
          break;
        }
      }
    }
    return found;
  }

  @Override
  public ProviderRecord read(Listed listed) throws ProviderException {
    JsonNode deal = listed.body();
    String advertiser = deal.path("advertiserId").asText("");
    JsonNode vehicle = null;
    String stockId = text(deal.path("stock"), "stockId");
    if (stockId != null && !advertiser.isBlank()) {
      try {
        vehicle =
            client
                .stock(advertiser, stockId)
                .map(s -> s.path("results").path(0).path("vehicle"))
                .filter(v -> v.isObject())
                .orElse(null);
      } catch (ProviderException ex) {
        if (ex.retryLater()) throw ex;
        // A refused stock lookup leaves the vehicle out; the deal still becomes a lead.
      }
    }
    JsonNode messages = null;
    String messagesId = text(deal.path("messages"), "id");
    if (messagesId != null && !advertiser.isBlank()) {
      try {
        messages = client.messages(advertiser, messagesId).orElse(null);
      } catch (ProviderException ex) {
        if (ex.retryLater()) throw ex;
      }
    }
    ObjectNode raw = json.createObjectNode();
    raw.set("deal", deal);
    if (vehicle != null) {
      // Only what identifies the vehicle: the stock item also carries the advert and media.
      ObjectNode v = raw.putObject("vehicle");
      for (String field :
          List.of("registration", "make", "model", "derivative", "fuelType", "transmissionType")) {
        if (vehicle.hasNonNull(field)) v.set(field, vehicle.get(field));
      }
    }
    if (messages != null) {
      raw.set("messages", messages.path("messages"));
    }
    String site = settings.advertisers().get(advertiser);
    return new ProviderRecord(listed.key(), listed.version(), raw.toString(), map(raw, site));
  }

  /** The enquiry a stored deal says (unit-tested against Autotrader's documented example). */
  static NormalisedEnquiry map(JsonNode raw, String siteCode) {
    JsonNode deal = raw.path("deal");
    JsonNode consumer = deal.path("consumer");
    JsonNode vehicle = raw.path("vehicle");
    String vehicleName = vehicleName(vehicle);
    StringBuilder message = new StringBuilder();
    for (String text : customerMessages(raw.path("messages"))) {
      message.append(text).append("\n\n");
    }
    line(message, "Vehicle", vehicleName);
    line(message, "Registration", text(vehicle, "registration"));
    line(message, "Price", money(deal.path("price").path("totalPrice").path("amountGBP")));
    line(message, "Deal status", text(deal, "consumerDealStatus"));
    line(message, "Reservation", reservation(deal.path("reservation")));
    line(message, "Appointment", appointment(deal.path("appointment")));
    line(message, "Part exchange", deal.path("partExchange").hasNonNull("id") ? "Yes" : null);
    line(
        message,
        "Finance application",
        deal.path("financeApplication").hasNonNull("id") ? "Yes" : null);
    line(message, "Buying intent", intent(deal.path("buyingSignals")));
    line(message, "Autotrader deal", text(deal, "dealId"));
    return new NormalisedEnquiry(
        text(consumer, "firstName"),
        text(consumer, "lastName"),
        text(consumer, "email"),
        text(consumer, "phone"),
        text(vehicle, "registration"),
        null,
        SOURCE,
        vehicleName == null ? "Autotrader deal" : "Autotrader deal: " + vehicleName,
        message.toString().trim(),
        siteCode);
  }

  @Override
  public String describeChange(String previousRaw, String currentRaw) {
    try {
      return change(json.readTree(previousRaw), json.readTree(currentRaw));
    } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
      return null;
    }
  }

  /** One line naming what a salesperson would want to know changed; null when nothing did. */
  static String change(JsonNode before, JsonNode after) {
    JsonNode a = before.path("deal");
    JsonNode b = after.path("deal");
    List<String> parts = new ArrayList<>();
    changed(parts, "Deal status", text(a, "consumerDealStatus"), text(b, "consumerDealStatus"));
    changed(
        parts, "Dealer status", text(a, "advertiserDealStatus"), text(b, "advertiserDealStatus"));
    String cancelled = text(b, "consumerCancellationReason");
    if (cancelled != null && !cancelled.equals(text(a, "consumerCancellationReason"))) {
      parts.add("customer's reason: " + cancelled);
    }
    changed(
        parts,
        "Reservation",
        reservation(a.path("reservation")),
        reservation(b.path("reservation")));
    changed(
        parts,
        "Appointment",
        appointment(a.path("appointment")),
        appointment(b.path("appointment")));
    if (!a.path("partExchange").hasNonNull("id") && b.path("partExchange").hasNonNull("id")) {
      parts.add("part exchange added");
    }
    if (!a.path("financeApplication").hasNonNull("id")
        && b.path("financeApplication").hasNonNull("id")) {
      parts.add("finance application started");
    }
    List<String> old = customerMessages(before.path("messages"));
    List<String> now = customerMessages(after.path("messages"));
    if (now.size() > old.size()) {
      parts.add("new message: " + String.join(" / ", now.subList(old.size(), now.size())));
    }
    return parts.isEmpty() ? null : "Autotrader deal updated: " + String.join("; ", parts);
  }

  private static void changed(List<String> parts, String label, String before, String after) {
    if (after != null && !after.equals(before)) {
      parts.add(label + (before == null ? " " : " " + before + " \u2192 ") + after);
    }
  }

  /** What the customer wrote, oldest first; the dealer's own replies are left out. */
  private static List<String> customerMessages(JsonNode messages) {
    List<String> out = new ArrayList<>();
    if (messages.isArray()) {
      for (JsonNode m : messages) {
        String from = m.path("from").asText("");
        String text = text(m, "message");
        if (text != null && !"advertiser".equalsIgnoreCase(from)) {
          out.add(text);
        }
      }
    }
    return out;
  }

  private static String vehicleName(JsonNode vehicle) {
    String make = text(vehicle, "make");
    String model = text(vehicle, "model");
    String derivative = text(vehicle, "derivative");
    String name = String.join(" ", nonNull(make, model, derivative));
    return name.isBlank() ? null : name;
  }

  private static String reservation(JsonNode r) {
    String status = text(r, "status");
    if (status == null) return null;
    String fee = money(r.path("fee").path("amountGBP"));
    String feeStatus = text(r.path("fee"), "status");
    return fee == null
        ? status
        : status
            + ", fee "
            + fee
            + (feeStatus == null ? "" : " " + feeStatus.toLowerCase(Locale.UK));
  }

  private static String appointment(JsonNode a) {
    String type = text(a, "type");
    String at = text(a, "preferredDateTime");
    if (type == null && at == null) return null;
    String when = null;
    if (at != null) {
      try {
        when = WHEN.format(Instant.parse(at));
      } catch (java.time.format.DateTimeParseException ex) {
        when = at;
      }
    }
    return String.join(", ", nonNull(type, when));
  }

  private static String intent(JsonNode signals) {
    String intent = text(signals, "intent");
    if (intent == null) return null;
    JsonNode score = signals.path("dealIntentScore");
    return score.isNumber() ? intent + " (score " + score.asInt() + ")" : intent;
  }

  private static String money(JsonNode amount) {
    if (!amount.isNumber() && !amount.isTextual()) return null;
    try {
      BigDecimal value = new BigDecimal(amount.asText());
      NumberFormat format = NumberFormat.getCurrencyInstance(Locale.UK);
      format.setMaximumFractionDigits(value.stripTrailingZeros().scale() > 0 ? 2 : 0);
      return format.format(value);
    } catch (NumberFormatException ex) {
      return null;
    }
  }

  private static void line(StringBuilder out, String label, String value) {
    if (value != null && !value.isBlank()) {
      out.append(label).append(": ").append(value).append('\n');
    }
  }

  private static List<String> nonNull(String... values) {
    List<String> out = new ArrayList<>();
    for (String v : values) if (v != null && !v.isBlank()) out.add(v);
    return out;
  }

  static String text(JsonNode node, String field) {
    JsonNode v = node.path(field);
    if (v.isMissingNode() || v.isNull()) return null;
    String s = v.asText("").trim();
    return s.isEmpty() ? null : s;
  }
}
