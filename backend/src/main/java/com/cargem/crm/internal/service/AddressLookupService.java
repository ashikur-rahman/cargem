package com.cargem.crm.internal.service;

import com.cargem.crm.api.AddressDtos;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Postcode address lookup through EasyPostcodes (ADR-114, EP-ADDR-001). Called from the server
 * only: the key comes from {@code EASYPOSTCODES_API_KEY}, is sent once as the {@code Key} header
 * and never reaches the browser or a log. The postcode is not logged either. Plain JDK {@link
 * HttpClient}, no new dependency.
 */
@Service
public class AddressLookupService {

  private static final Logger log = LoggerFactory.getLogger(AddressLookupService.class);
  private static final Pattern UK_POSTCODE =
      Pattern.compile("^[A-Z]{1,2}[0-9][A-Z0-9]?[0-9][A-Z]{2}$");
  private static final Duration TIMEOUT = Duration.ofSeconds(5);

  private final String key;
  private final String baseUrl;
  private final ObjectMapper json;
  private final HttpClient http;

  public AddressLookupService(
      @Value("${cargem.address-lookup.key:}") String key,
      @Value("${cargem.address-lookup.base-url:https://api.easypostcodes.com}") String baseUrl,
      ObjectMapper json) {
    this.key = key == null ? "" : key.trim();
    this.baseUrl = baseUrl.replaceAll("/+$", "");
    this.json = json;
    this.http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
  }

  public boolean configured() {
    return !key.isEmpty();
  }

  /** The addresses at a UK postcode; empty when the provider knows none. */
  public List<AddressDtos.Address> lookup(String postcode) {
    String compact = compact(postcode);
    if (!configured()) {
      throw new DomainException(ErrorCode.ADDRESS_LOOKUP_UNAVAILABLE);
    }
    HttpRequest request =
        HttpRequest.newBuilder(
                URI.create(
                    baseUrl + "/addresses/" + URLEncoder.encode(compact, StandardCharsets.UTF_8)))
            .timeout(TIMEOUT)
            .header("Key", key)
            .header("Accept", "application/json")
            .GET()
            .build();
    HttpResponse<String> response;
    try {
      response = http.send(request, HttpResponse.BodyHandlers.ofString());
    } catch (IOException ex) {
      log.warn("Address lookup failed: {}", ex.getClass().getSimpleName());
      throw new DomainException(ErrorCode.ADDRESS_LOOKUP_UNAVAILABLE);
    } catch (InterruptedException ex) {
      Thread.currentThread().interrupt();
      throw new DomainException(ErrorCode.ADDRESS_LOOKUP_UNAVAILABLE);
    }
    if (response.statusCode() == 404) {
      return List.of();
    }
    if (response.statusCode() != 200) {
      // The status only: never the postcode, the key or the body.
      log.warn("Address lookup answered HTTP {}", response.statusCode());
      throw new DomainException(ErrorCode.ADDRESS_LOOKUP_UNAVAILABLE);
    }
    return parse(response.body(), json);
  }

  /** "rm13 8ab" → "RM138AB"; anything that is not a UK postcode is refused. */
  static String compact(String postcode) {
    String c = postcode == null ? "" : postcode.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    if (!UK_POSTCODE.matcher(c).matches()) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "That is not a UK postcode");
    }
    return c;
  }

  /** The provider's address array, shaped for a customer record; the envelope address first. */
  static List<AddressDtos.Address> parse(String body, ObjectMapper json) {
    JsonNode root;
    try {
      root = json.readTree(body);
    } catch (IOException ex) {
      throw new DomainException(ErrorCode.ADDRESS_LOOKUP_UNAVAILABLE);
    }
    List<AddressDtos.Address> out = new ArrayList<>();
    if (root == null || !root.isArray()) {
      return out;
    }
    for (JsonNode a : root) {
      JsonNode env = a.path("envelopeAddress");
      String line1 = text(env, "addressLine1");
      String line2 = text(env, "addressLine2");
      String org = text(env, "organisation");
      if (line1 == null) {
        line1 =
            join(
                ", ",
                text(a, "subBuildingName"),
                text(a, "buildingName"),
                join(" ", text(a, "buildingNumber"), text(a, "thoroughfareAndDescriptor")));
        line2 = text(a, "dependentLocality");
      }
      if (org != null) {
        line2 = line2 == null ? line1 : line1 + ", " + line2;
        line1 = org;
      }
      String town = firstNonNull(text(env, "town"), text(a, "postTown"));
      String county = firstNonNull(text(env, "county"), text(a, "county"));
      String postcode = firstNonNull(text(env, "postCode"), text(a, "postCode"));
      String label =
          firstNonNull(text(env, "summaryLine"), join(", ", line1, line2, town, postcode));
      out.add(
          new AddressDtos.Address(
              label, line1, line2, titleCase(town), titleCase(county), postcode));
    }
    return out;
  }

  private static String text(JsonNode node, String field) {
    JsonNode v = node == null ? null : node.get(field);
    if (v == null || v.isNull()) {
      return null;
    }
    String s = v.asText().trim();
    return s.isEmpty() ? null : s;
  }

  private static String join(String sep, String... parts) {
    StringBuilder b = new StringBuilder();
    for (String p : parts) {
      if (p != null && !p.isBlank()) {
        if (!b.isEmpty()) {
          b.append(sep);
        }
        b.append(p.trim());
      }
    }
    return b.isEmpty() ? null : b.toString();
  }

  private static String firstNonNull(String a, String b) {
    return a != null ? a : b;
  }

  /** The provider writes towns and counties in capitals; the customer record does not. */
  static String titleCase(String s) {
    if (s == null) {
      return null;
    }
    StringBuilder b = new StringBuilder(s.length());
    boolean start = true;
    for (char ch : s.toLowerCase(Locale.ROOT).toCharArray()) {
      b.append(start ? Character.toUpperCase(ch) : ch);
      start = ch == ' ' || ch == '-' || ch == '\'';
    }
    return b.toString();
  }
}
