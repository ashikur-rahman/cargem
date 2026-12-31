package com.cargem.integration.internal.mailbox;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A stand-in for Microsoft sign-in and Graph on localhost (JDK HttpServer: no dependency). It
 * serves one mailbox, records every request path, and can be told to refuse.
 */
final class FakeGraph implements AutoCloseable {

  static final String SECRET = "fake-secret-value-never-logged";
  private static final Pattern MESSAGE_ID = Pattern.compile("(?mi)^Message-ID:\\s*(\\S+)");

  record Message(String id, String internetMessageId, Instant receivedAt, byte[] mime) {}

  final HttpServer server;
  final List<String> requests = Collections.synchronizedList(new ArrayList<>());
  final Map<String, Message> messages = Collections.synchronizedMap(new LinkedHashMap<>());
  final List<String> failures = Collections.synchronizedList(new ArrayList<>());

  /** Message ids whose content is refused, with the status of the refusal. */
  final Map<String, Integer> refused = Collections.synchronizedMap(new LinkedHashMap<>());

  /** The message whose download stops halfway, with the connection left open. */
  volatile String stalled;

  volatile int listStatus = 200;
  volatile int pageSize = 2;
  volatile String tokenError;

  FakeGraph() throws IOException {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/login", this::login);
    server.createContext(
        "/graph",
        ex -> {
          try {
            graph(ex);
          } catch (RuntimeException | IOException e) {
            failures.add(e.toString());
            send(ex, 500, "{}");
          }
        });
    server.start();
  }

  String base() {
    return "http://127.0.0.1:" + server.getAddress().getPort();
  }

  void add(String id, String fixtureText, Instant receivedAt) {
    Matcher m = MESSAGE_ID.matcher(fixtureText);
    messages.put(
        id,
        new Message(
            id,
            m.find() ? m.group(1) : null,
            receivedAt,
            fixtureText.getBytes(StandardCharsets.ISO_8859_1)));
  }

  long downloads() {
    return requests.stream().filter(r -> r.endsWith("/$value")).count();
  }

  private void login(HttpExchange ex) throws IOException {
    requests.add("POST " + ex.getRequestURI().getPath());
    String form = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    if (tokenError != null || !form.contains("client_secret=" + SECRET)) {
      send(
          ex,
          401,
          "{\"error\":\"invalid_client\",\"error_codes\":[7000215],\"error_description\":\"echo "
              + form
              + "\"}");
      return;
    }
    send(ex, 200, "{\"access_token\":\"tok-1\",\"expires_in\":3600,\"token_type\":\"Bearer\"}");
  }

  private void graph(HttpExchange ex) throws IOException {
    String raw = ex.getRequestURI().getRawPath();
    String query = ex.getRequestURI().getRawQuery();
    requests.add("GET " + raw + (query == null ? "" : "?" + query));
    if (!"Bearer tok-1".equals(ex.getRequestHeaders().getFirst("Authorization"))) {
      send(ex, 401, "{}");
      return;
    }
    String prefix = "/graph/users/sales%40cargem.example/";
    if (!raw.startsWith(prefix)) {
      send(ex, 403, "{\"error\":{\"code\":\"ErrorAccessDenied\"}}");
      return;
    }
    String rest = raw.substring(prefix.length());
    if (rest.startsWith("mailFolders/inbox/messages")) {
      if (listStatus != 200) {
        send(ex, listStatus, "{\"error\":{\"code\":\"ErrorAccessDenied\"}}");
        return;
      }
      String q = URLDecoder.decode(query, StandardCharsets.UTF_8);
      Matcher since = Pattern.compile("receivedDateTime ge ([^&]+)").matcher(q);
      Instant from = since.find() ? Instant.parse(since.group(1)) : Instant.EPOCH;
      Matcher skipM = Pattern.compile("\\$skip=(\\d+)").matcher(q);
      int skip = skipM.find() ? Integer.parseInt(skipM.group(1)) : 0;
      List<Message> all =
          messages.values().stream()
              .filter(m -> !m.receivedAt().isBefore(from))
              .sorted((a, b) -> a.receivedAt().compareTo(b.receivedAt()))
              .toList();
      List<Message> page = all.stream().skip(skip).limit(pageSize).toList();
      StringBuilder body = new StringBuilder("{\"value\":[");
      for (int i = 0; i < page.size(); i++) {
        Message m = page.get(i);
        if (i > 0) body.append(',');
        body.append("{\"id\":\"")
            .append(m.id())
            .append("\",\"internetMessageId\":")
            .append(m.internetMessageId() == null ? "null" : "\"" + m.internetMessageId() + "\"")
            .append(",\"receivedDateTime\":\"")
            .append(m.receivedAt())
            .append("\"}");
      }
      body.append(']');
      if (skip + pageSize < all.size()) {
        body.append(",\"@odata.nextLink\":\"")
            .append(base())
            .append(raw)
            .append('?')
            .append(query.replaceAll("&\\$skip=\\d+", ""))
            .append("&$skip=")
            .append(skip + pageSize)
            .append('"');
      }
      send(ex, 200, body.append('}').toString());
      return;
    }
    Matcher value = Pattern.compile("messages/([^/]+)/\\$value").matcher(rest);
    if (value.matches()) {
      Message m = messages.get(URLDecoder.decode(value.group(1), StandardCharsets.UTF_8));
      if (m == null) {
        send(ex, 404, "{}");
        return;
      }
      if (refused.containsKey(m.id())) {
        send(
            ex, refused.get(m.id()), "{\"error\":{\"code\":\"ErrorMimeContentConversionFailed\"}}");
        return;
      }
      ex.sendResponseHeaders(200, m.mime().length);
      if (m.id().equals(stalled)) {
        ex.getResponseBody().write(m.mime(), 0, m.mime().length / 2);
        ex.getResponseBody().flush();
        return;
      }
      try (OutputStream out = ex.getResponseBody()) {
        out.write(m.mime());
      }
      return;
    }
    send(ex, 404, "{}");
  }

  private static void send(HttpExchange ex, int status, String body) throws IOException {
    byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
    ex.getResponseHeaders().add("Content-Type", "application/json");
    ex.sendResponseHeaders(status, bytes.length);
    try (OutputStream out = ex.getResponseBody()) {
      out.write(bytes);
    }
  }

  @Override
  public void close() {
    server.stop(0);
  }
}
