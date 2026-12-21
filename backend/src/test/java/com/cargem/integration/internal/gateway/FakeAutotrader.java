package com.cargem.integration.internal.gateway;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A stand-in for Autotrader Connect on localhost (JDK HttpServer: no dependency). It checks the key
 * and secret, issues a token, and serves deals, stock and messages; it can be told to refuse.
 */
final class FakeAutotrader implements AutoCloseable {

  static final String KEY = "fake-autotrader-key";
  static final String SECRET = "fake-autotrader-secret-never-logged";
  static final String TOKEN = "fake-token-never-logged";
  static final String ADVERTISER = "526502";

  private final ObjectMapper json = new ObjectMapper();
  final HttpServer server;
  final List<String> requests = Collections.synchronizedList(new ArrayList<>());
  final List<String> failures = Collections.synchronizedList(new ArrayList<>());
  final Map<String, ObjectNode> deals = Collections.synchronizedMap(new LinkedHashMap<>());
  final Map<String, JsonNode> messages = Collections.synchronizedMap(new LinkedHashMap<>());
  volatile JsonNode stock;
  volatile int dealsStatus = 200;
  volatile int authentications;

  FakeAutotrader() throws IOException {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/",
        ex -> {
          try {
            handle(ex);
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

  void reset() {
    requests.clear();
    failures.clear();
    deals.clear();
    messages.clear();
    stock = null;
    dealsStatus = 200;
    authentications = 0;
  }

  void add(ObjectNode deal) {
    deals.put(deal.get("dealId").asText(), deal);
  }

  private void handle(HttpExchange ex) throws IOException {
    String path = ex.getRequestURI().getPath();
    String query = ex.getRequestURI().getRawQuery();
    requests.add(ex.getRequestMethod() + " " + path);
    if ("/authenticate".equals(path)) {
      String form;
      try (InputStream in = ex.getRequestBody()) {
        form = new String(in.readAllBytes(), StandardCharsets.UTF_8);
      }
      if (!form.contains("key=" + KEY) || !form.contains("secret=" + SECRET)) {
        send(ex, 401, "{\"message\":\"bad credentials\"}");
        return;
      }
      authentications++;
      send(
          ex,
          200,
          "{\"access_token\":\""
              + TOKEN
              + "\",\"expires_at\":\""
              + Instant.now().plusSeconds(900)
              + "\"}");
      return;
    }
    if (!("Bearer " + TOKEN).equals(ex.getRequestHeaders().getFirst("Authorization"))) {
      send(ex, 401, "{}");
      return;
    }
    if (query == null || !query.contains("advertiserId=" + ADVERTISER)) {
      send(ex, 403, "{}");
      return;
    }
    if ("/deals".equals(path)) {
      if (dealsStatus != 200) {
        send(ex, dealsStatus, "{}");
        return;
      }
      ObjectNode body = json.createObjectNode();
      ArrayNode results = body.putArray("results");
      boolean firstPage = query.contains("page=1&") || query.endsWith("page=1");
      if (firstPage) {
        deals.values().forEach(results::add);
      }
      body.put("totalResults", deals.size());
      send(ex, 200, body.toString());
      return;
    }
    if ("/stock".equals(path)) {
      send(ex, stock == null ? 404 : 200, stock == null ? "{}" : stock.toString());
      return;
    }
    if (path.startsWith("/messages/")) {
      JsonNode thread = messages.get(path.substring("/messages/".length()));
      send(ex, thread == null ? 404 : 200, thread == null ? "{}" : thread.toString());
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
