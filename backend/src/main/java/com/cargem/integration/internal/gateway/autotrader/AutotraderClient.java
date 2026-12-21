package com.cargem.integration.internal.gateway.autotrader;

import com.cargem.integration.internal.gateway.LeadProvider.ProviderException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * The Autotrader Connect REST calls the gateway needs (ADR-132): authenticate, list deals, one
 * stock item's vehicle and a deal's messages. Plain JDK {@link HttpClient}: no new dependency.
 *
 * <p>The access token lives only in memory, for its own lifetime less a minute; it is never logged
 * or stored. Error messages name the HTTP status, never a response body.
 */
@Component
public class AutotraderClient {

  private static final int MAX_BODY_BYTES = 5 * 1024 * 1024;
  private static final Duration TIMEOUT = Duration.ofSeconds(20);

  private final AutotraderSettings settings;
  private final ObjectMapper json;
  private final Clock clock;
  private final HttpClient http;

  private String token;
  private Instant tokenExpires = Instant.EPOCH;

  public AutotraderClient(AutotraderSettings settings, ObjectMapper json, Clock clock) {
    this.settings = settings;
    this.json = json;
    this.clock = clock;
    this.http =
        HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
  }

  /** GET /deals: one page of the advertiser's deals submitted since {@code from}. */
  public JsonNode deals(String advertiserId, LocalDate from, int page, int pageSize)
      throws ProviderException {
    return get(
            "/deals?advertiserId="
                + enc(advertiserId)
                + "&from="
                + from
                + "&page="
                + page
                + "&pageSize="
                + pageSize
                + "&sort=submittedDateDesc",
            true)
        .orElseThrow(() -> new ProviderException("Autotrader returned no deals list", true));
  }

  /** GET /stock for one stock id, vehicle details only; empty when Autotrader has no such stock. */
  public Optional<JsonNode> stock(String advertiserId, String stockId) throws ProviderException {
    return get(
        "/stock?advertiserId="
            + enc(advertiserId)
            + "&stockId="
            + enc(stockId)
            + "&vehicle=true&advertiser=false&adverts=false&metadata=false&media=false"
            + "&history=false&check=false&features=false",
        false);
  }

  /** GET /messages/{id}; empty when there is no such thread. */
  public Optional<JsonNode> messages(String advertiserId, String messagesId)
      throws ProviderException {
    return get("/messages/" + enc(messagesId) + "?advertiserId=" + enc(advertiserId), false);
  }

  /**
   * A GET with the bearer token. A 401 drops the token and tries once more. {@code required}: a 404
   * is an error rather than "not found".
   */
  private Optional<JsonNode> get(String pathAndQuery, boolean required) throws ProviderException {
    for (int attempt = 0; attempt < 2; attempt++) {
      HttpRequest request =
          HttpRequest.newBuilder(URI.create(settings.baseUrl() + pathAndQuery))
              .timeout(TIMEOUT)
              .header("Authorization", "Bearer " + token())
              .header("Accept", "application/json")
              .GET()
              .build();
      HttpResponse<InputStream> response = send(request);
      int status = response.statusCode();
      if (status == 401 && attempt == 0) {
        drain(response);
        synchronized (this) {
          token = null;
          tokenExpires = Instant.EPOCH;
        }
        continue;
      }
      if (status == 404 && !required) {
        drain(response);
        return Optional.empty();
      }
      if (status / 100 != 2) {
        drain(response);
        throw failure(status);
      }
      return Optional.of(parse(response));
    }
    throw new ProviderException("Autotrader refused the credentials (HTTP 401)", false);
  }

  /** POST /authenticate with the key and secret as a form; the token is kept in memory only. */
  synchronized String token() throws ProviderException {
    Instant now = clock.instant();
    if (token != null && now.isBefore(tokenExpires)) {
      return token;
    }
    String form = "key=" + enc(settings.apiKey()) + "&secret=" + enc(settings.apiSecret());
    HttpRequest request =
        HttpRequest.newBuilder(URI.create(settings.baseUrl() + "/authenticate"))
            .timeout(TIMEOUT)
            .header("Content-Type", "application/x-www-form-urlencoded")
            .header("Accept", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(form))
            .build();
    HttpResponse<InputStream> response = send(request);
    if (response.statusCode() / 100 != 2) {
      drain(response);
      int status = response.statusCode();
      throw status == 401 || status == 403 || status == 400
          ? new ProviderException(
              "Autotrader refused the key and secret (HTTP " + status + ")", false)
          : failure(status);
    }
    JsonNode body = parse(response);
    String issued = body.path("access_token").asText(null);
    if (issued == null || issued.isBlank()) {
      throw new ProviderException("Autotrader returned no access token", true);
    }
    Instant expires = now.plus(Duration.ofMinutes(14));
    try {
      if (body.hasNonNull("expires_at")) {
        expires = Instant.parse(body.get("expires_at").asText());
      }
    } catch (java.time.format.DateTimeParseException ignored) {
      // keep the documented 15-minute lifetime
    }
    token = issued;
    tokenExpires = expires.minus(Duration.ofMinutes(1));
    return token;
  }

  private HttpResponse<InputStream> send(HttpRequest request) throws ProviderException {
    try {
      return http.send(request, HttpResponse.BodyHandlers.ofInputStream());
    } catch (IOException ex) {
      throw new ProviderException("Autotrader could not be reached", true);
    } catch (InterruptedException ex) {
      Thread.currentThread().interrupt();
      throw new ProviderException("The fetch was interrupted", true);
    }
  }

  private JsonNode parse(HttpResponse<InputStream> response) throws ProviderException {
    try (InputStream in = response.body()) {
      byte[] bytes = in.readNBytes(MAX_BODY_BYTES + 1);
      if (bytes.length > MAX_BODY_BYTES) {
        throw new ProviderException("Autotrader sent a response larger than 5 MB", false);
      }
      return json.readTree(bytes);
    } catch (IOException ex) {
      throw new ProviderException("Autotrader sent a response that is not JSON", true);
    }
  }

  private static void drain(HttpResponse<InputStream> response) {
    try (InputStream in = response.body()) {
      in.readNBytes(64 * 1024);
    } catch (IOException ignored) {
      // the body is never read for an error
    }
  }

  private static ProviderException failure(int status) {
    if (status == 429) {
      return new ProviderException("Autotrader asked us to slow down (HTTP 429)", true);
    }
    if (status >= 500) {
      return new ProviderException("Autotrader had a server error (HTTP " + status + ")", true);
    }
    if (status == 401 || status == 403) {
      return new ProviderException(
          "Autotrader refused access (HTTP " + status + "): check the advertiser id", false);
    }
    return new ProviderException("Autotrader refused the request (HTTP " + status + ")", false);
  }

  private static String enc(String value) {
    return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
  }
}
