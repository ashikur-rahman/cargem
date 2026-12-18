package com.cargem.integration.internal.mailbox;

import com.cargem.platform.api.MailTransport;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Sends a salesperson's email as their own Microsoft 365 mailbox through Graph {@code sendMail}
 * (ADR-129), so the customer sees it from them, replies reach their inbox and a copy is kept in
 * their Sent Items. Only addresses of the configured domains are sent as; anyone else goes out as
 * the shared mailbox with replies to them. Off unless {@code M365_SEND_ENABLED=true}.
 *
 * <p>Logs status and Microsoft error codes only: never a token, address, subject or body.
 */
@Component
public class GraphMailSender implements MailTransport {

  private static final Logger log = LoggerFactory.getLogger(GraphMailSender.class);
  private static final Duration TIMEOUT = Duration.ofSeconds(30);

  private final M365Settings settings;
  private final GraphMailbox graph;
  private final ObjectMapper json;
  private final HttpClient http;

  public GraphMailSender(M365Settings settings, GraphMailbox graph, ObjectMapper json) {
    this.settings = settings;
    this.graph = graph;
    this.json = json;
    this.http =
        HttpClient.newBuilder()
            .connectTimeout(TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
  }

  @Override
  public boolean enabled() {
    return settings.sendConfigured();
  }

  @Override
  public boolean sendsAs(String address) {
    if (address == null) {
      return false;
    }
    String a = address.trim().toLowerCase(Locale.ROOT);
    int at = a.lastIndexOf('@');
    return at > 0 && settings.sendDomains().contains(a.substring(at + 1));
  }

  @Override
  public String fallbackSender() {
    return settings.sendFallback();
  }

  @Override
  public void send(
      String from, String replyTo, String to, String subject, String textBody, String htmlBody) {
    if (!sendsAs(from)) {
      throw new IllegalStateException("Email can only be sent from a mailbox of the dealership");
    }
    HttpResponse<InputStream> response =
        post(from, body(replyTo, to, subject, textBody, htmlBody), true);
    int status = response.statusCode();
    if (status == 202) {
      return;
    }
    String code = errorCode(response);
    log.warn("Graph sendMail refused: HTTP {} ({})", status, code);
    throw new IllegalStateException(
        switch (status) {
          case 403 ->
              "Microsoft 365 did not allow sending as this mailbox (403, "
                  + code
                  + "): the app needs Mail.Send for it";
          case 404 -> "Microsoft 365 has no mailbox for the sender's address (404, " + code + ")";
          case 429 -> "Microsoft 365 asked us to slow down (429): try again shortly";
          default -> "Microsoft 365 did not accept the email (" + status + ", " + code + ")";
        });
  }

  private String body(String replyTo, String to, String subject, String text, String html) {
    ObjectNode root = json.createObjectNode();
    ObjectNode message = root.putObject("message");
    message.put("subject", subject);
    ObjectNode content = message.putObject("body");
    content.put("contentType", html != null ? "HTML" : "Text");
    content.put("content", html != null ? html : text);
    message.putArray("toRecipients").addObject().putObject("emailAddress").put("address", to);
    if (replyTo != null && !replyTo.isBlank()) {
      ArrayNode reply = message.putArray("replyTo");
      reply.addObject().putObject("emailAddress").put("address", replyTo);
    }
    root.put("saveToSentItems", true);
    try {
      return json.writeValueAsString(root);
    } catch (IOException ex) {
      throw new IllegalArgumentException("The email could not be composed", ex);
    }
  }

  private HttpResponse<InputStream> post(String from, String payload, boolean retry) {
    String token;
    try {
      token = graph.token();
    } catch (MailboxSource.MailboxException ex) {
      throw new IllegalStateException(ex.getMessage());
    }
    HttpRequest request =
        HttpRequest.newBuilder(
                URI.create(
                    settings.graphBaseUrl()
                        + "/users/"
                        + URLEncoder.encode(from, StandardCharsets.UTF_8)
                        + "/sendMail"))
            .timeout(TIMEOUT)
            .header("Authorization", "Bearer " + token)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
            .build();
    HttpResponse<InputStream> response;
    try {
      response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
    } catch (IOException ex) {
      throw new IllegalStateException("Could not reach Microsoft 365");
    } catch (InterruptedException ex) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Interrupted while sending through Microsoft 365");
    }
    if (response.statusCode() == 401 && retry) {
      graph.forgetToken();
      return post(from, payload, false);
    }
    return response;
  }

  private String errorCode(HttpResponse<InputStream> response) {
    try (InputStream body = response.body()) {
      return json.readTree(body.readNBytes(16_384)).path("error").path("code").asText("no code");
    } catch (IOException | RuntimeException ex) {
      return "no code";
    }
  }
}
