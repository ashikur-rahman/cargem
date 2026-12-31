package com.cargem.integration.internal.mailbox;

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
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Reads {@code M365_EMAIL} through Microsoft Graph with the client-credentials flow (ADR-102). Uses
 * only {@code GET} on {@code /users/{that mailbox}/...}: it never changes mail (sending is {@link
 * GraphMailSender}, ADR-129), and the mailbox in every URL is the configured one, never a value
 * from a request. Microsoft's side must also restrict the app to this mailbox (RBAC for
 * Applications); see the setup guide.
 *
 * <p>Plain JDK {@link HttpClient}: no Microsoft SDK, so no new dependency (AGENTS §2).
 */
@Component
public class GraphMailbox implements MailboxSource {

  /**
   * Step-by-step trace for engineers, off unless M365_LOG_LEVEL=DEBUG. Logs steps, HTTP statuses,
   * Microsoft error codes, granted role names and counts: never a token, secret, sender, subject or
   * message content (INT-R-39).
   */
  private static final Logger log = LoggerFactory.getLogger(GraphMailbox.class);

  private static final Duration TIMEOUT = Duration.ofSeconds(30);

  /** Enough for the largest message Cargem takes, on a slow line. */
  private static final Duration READ_LIMIT = Duration.ofMinutes(2);

  private static final int PAGE = 50;

  /**
   * Refusals of the app or of too many requests. Anything else on fetching a message (gone since it
   * was listed, not to be turned into an email, no answer in time) may be about that one alone.
   */
  private static final Set<Integer> WHOLE_MAILBOX = Set.of(401, 403, 429);

  private final M365Settings settings;
  private final ObjectMapper json;
  private final Clock clock;
  private final HttpClient http;
  private final Duration readLimit;

  private String token;
  private Instant tokenExpires = Instant.EPOCH;

  @Autowired
  public GraphMailbox(M365Settings settings, ObjectMapper json, Clock clock) {
    this(settings, json, clock, READ_LIMIT);
  }

  GraphMailbox(M365Settings settings, ObjectMapper json, Clock clock, Duration readLimit) {
    this.settings = settings;
    this.json = json;
    this.clock = clock;
    this.readLimit = readLimit;
    this.http =
        HttpClient.newBuilder()
            .connectTimeout(TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
  }

  @Override
  public String mailbox() {
    return settings.mailbox();
  }

  @Override
  public List<Summary> receivedSince(Instant since, int max) {
    String filter =
        "receivedDateTime ge "
            + DateTimeFormatter.ISO_INSTANT.format(since.truncatedTo(ChronoUnit.SECONDS));
    String url =
        mailboxUrl()
            + "/mailFolders/"
            + enc(settings.folder())
            + "/messages?$select=id,internetMessageId,receivedDateTime"
            + "&$filter="
            + enc(filter)
            + "&$orderby="
            + enc("receivedDateTime asc")
            + "&$top="
            + Math.min(PAGE, max);
    log.debug("Graph: listing folder '{}' received since {}", settings.folder(), since);
    List<Summary> out = new ArrayList<>();
    while (url != null && out.size() < max) {
      JsonNode page = getJson(url);
      log.debug("Graph: page of {} message(s)", page.path("value").size());
      for (JsonNode m : page.path("value")) {
        if (out.size() >= max) {
          break;
        }
        out.add(
            new Summary(
                m.path("id").asText(),
                m.hasNonNull("internetMessageId") ? m.get("internetMessageId").asText() : null,
                Instant.parse(m.path("receivedDateTime").asText())));
      }
      String next =
          page.hasNonNull("@odata.nextLink") ? page.get("@odata.nextLink").asText() : null;
      // Follow only Graph's own paging links for the same mailbox, never anywhere else.
      url = next != null && next.startsWith(mailboxUrl() + "/") ? next : null;
    }
    return out;
  }

  @Override
  public byte[] original(String id, int maxBytes) {
    HttpResponse<InputStream> response;
    try {
      response = send(get(mailboxUrl() + "/messages/" + enc(id) + "/$value"), true);
    } catch (MailboxException ex) {
      throw WHOLE_MAILBOX.contains(ex.status()) ? ex : new Unavailable(ex.getMessage());
    }
    try (InputStream body = response.body()) {
      byte[] raw = body.readNBytes(maxBytes + 1);
      if (raw.length > maxBytes) {
        throw new TooLarge();
      }
      if (raw.length == 0) {
        throw new Unavailable("Microsoft 365 returned an empty message");
      }
      return raw;
    } catch (IOException ex) {
      throw new Unavailable("Could not read a message from Microsoft 365");
    }
  }

  private String mailboxUrl() {
    return settings.graphBaseUrl() + "/users/" + enc(settings.mailbox());
  }

  private JsonNode getJson(String url) {
    HttpResponse<InputStream> response = send(get(url), true);
    try (InputStream body = response.body()) {
      return json.readTree(body);
    } catch (IOException ex) {
      throw new MailboxException("Microsoft 365 sent a reply that could not be read", ex);
    }
  }

  private HttpRequest.Builder get(String url) {
    return HttpRequest.newBuilder(URI.create(url)).timeout(TIMEOUT).GET();
  }

  private HttpResponse<InputStream> send(HttpRequest.Builder request, boolean retryOnExpiredToken) {
    HttpResponse<InputStream> response;
    try {
      response = answer(request.header("Authorization", "Bearer " + token()).build());
    } catch (IOException ex) {
      throw new MailboxException("Could not reach Microsoft 365", ex);
    } catch (InterruptedException ex) {
      Thread.currentThread().interrupt();
      throw new MailboxException("Interrupted while reading Microsoft 365", ex);
    }
    int status = response.statusCode();
    if (status == 200) {
      return response;
    }
    String graphCode = errorCode(response);
    log.debug("Graph: HTTP {} ({})", status, graphCode);
    if (status == 401 && retryOnExpiredToken) {
      token = null;
      return send(request, false);
    }
    throw new MailboxException(
        switch (status) {
          case 401 -> "Microsoft 365 refused the app's sign-in (401, " + graphCode + ")";
          case 403 ->
              "The app may not read "
                  + settings.mailbox()
                  + " (403, "
                  + graphCode
                  + "): check its Mail.Read grant";
          case 404 ->
              "Microsoft 365 has no mailbox or folder by that name (404, " + graphCode + ")";
          case 429 -> "Microsoft 365 asked us to slow down (429); the next check will continue";
          default -> "Microsoft 365 answered " + status + " (" + graphCode + ")";
        },
        status);
  }

  /**
   * The answer to a request. {@link #TIMEOUT} ends when it begins; one that stops halfway would
   * hold up every later email for good, so it is closed after a while, which ends the reading.
   */
  private HttpResponse<InputStream> answer(HttpRequest request)
      throws IOException, InterruptedException {
    HttpResponse<InputStream> response =
        http.send(request, HttpResponse.BodyHandlers.ofInputStream());
    CompletableFuture.delayedExecutor(readLimit.toMillis(), TimeUnit.MILLISECONDS)
        .execute(
            () -> {
              try {
                response.body().close();
              } catch (IOException ex) {
                log.debug("Graph: an answer could not be closed", ex);
              }
            });
    return response;
  }

  /** Graph's error code (e.g. ErrorAccessDenied) from a refused reply; the body is then closed. */
  private String errorCode(HttpResponse<InputStream> response) {
    try (InputStream body = response.body()) {
      return json.readTree(body.readNBytes(16_384)).path("error").path("code").asText("no code");
    } catch (IOException | RuntimeException ex) {
      return "no code";
    }
  }

  /** The application roles Entra put in the token (names only), for the debug trace. */
  private String rolesOf(String accessToken) {
    try {
      String[] parts = accessToken.split("\\.");
      JsonNode claims = json.readTree(java.util.Base64.getUrlDecoder().decode(parts[1]));
      return claims.path("roles").isMissingNode() ? "none" : claims.path("roles").toString();
    } catch (RuntimeException | IOException ex) {
      return "unreadable";
    }
  }

  /** Drops the cached token, after Graph refused it. */
  synchronized void forgetToken() {
    token = null;
  }

  /**
   * A client-credentials token, reused until a minute before it expires; shared with {@link
   * GraphMailSender}.
   */
  synchronized String token() {
    if (token != null && clock.instant().isBefore(tokenExpires)) {
      return token;
    }
    String form =
        "grant_type=client_credentials"
            + "&client_id="
            + enc(settings.clientId())
            + "&client_secret="
            + enc(settings.clientSecret())
            + "&scope="
            + enc("https://graph.microsoft.com/.default");
    HttpRequest request =
        HttpRequest.newBuilder(
                URI.create(
                    settings.loginBaseUrl()
                        + "/"
                        + enc(settings.tenantId())
                        + "/oauth2/v2.0/token"))
            .timeout(TIMEOUT)
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(form))
            .build();
    HttpResponse<InputStream> response;
    try {
      response = answer(request);
    } catch (IOException ex) {
      throw new MailboxException("Could not reach Microsoft sign-in", ex);
    } catch (InterruptedException ex) {
      Thread.currentThread().interrupt();
      throw new MailboxException("Interrupted while signing in to Microsoft", ex);
    }
    try (InputStream body = response.body()) {
      JsonNode node = json.readTree(body);
      if (response.statusCode() != 200 || !node.hasNonNull("access_token")) {
        // Codes only (e.g. invalid_client, AADSTS7000215); the description can echo request values.
        String code = node.path("error").asText("unknown");
        long aadsts = node.path("error_codes").path(0).asLong(0);
        throw new MailboxException(
            "Microsoft sign-in failed ("
                + code
                + (aadsts > 0 ? ", AADSTS" + aadsts : "")
                + "): "
                + signInAdvice(aadsts));
      }
      token = node.get("access_token").asText();
      if (log.isDebugEnabled()) {
        log.debug("Graph: signed in; application roles in the token: {}", rolesOf(token));
      }
      long seconds = node.path("expires_in").asLong(3600);
      tokenExpires = clock.instant().plusSeconds(Math.max(60, seconds - 60));
      return token;
    } catch (IOException ex) {
      throw new MailboxException("Microsoft sign-in sent a reply that could not be read", ex);
    }
  }

  /** What to fix, for the sign-in errors an administrator is likely to meet (setup guide §6). */
  static String signInAdvice(long aadsts) {
    return switch ((int) aadsts) {
      case 90002 -> "M365_TENANT_ID is not a known tenant: use the Directory (tenant) ID";
      case 700016 -> "M365_CLIENT_ID is not an app in this tenant: use the Application (client) ID";
      case 7000215 ->
          "M365_CLIENT_SECRET is not accepted: use the secret's Value (not its Secret ID)";
      case 7000222 -> "M365_CLIENT_SECRET has expired: create a new one in Entra";
      default -> "check M365_TENANT_ID, M365_CLIENT_ID and M365_CLIENT_SECRET";
    };
  }

  private static String enc(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
  }
}
