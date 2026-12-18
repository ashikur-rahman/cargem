package com.cargem.support;

import com.cargem.platform.api.error.ProblemDetail;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * A session-aware HTTP client for integration tests.
 *
 * <p>Handles the CSRF round trip and cookie jar so that a test expresses intent ("sell this vehicle
 * as a Sales Executive") rather than plumbing. Crucially it performs a genuine login, so the tests
 * exercise the real security chain rather than mocking it away.
 */
public class HttpSession {

  private final TestRestTemplate rest;
  private final ObjectMapper mapper;
  private final java.util.Map<String, String> cookies = new java.util.HashMap<>();

  public HttpSession(TestRestTemplate rest, ObjectMapper mapper) {
    this.rest = rest;
    this.mapper = mapper;
    bootstrapCsrf();
  }

  private void bootstrapCsrf() {
    ResponseEntity<String> response =
        rest.exchange("/api/v1/auth/csrf", HttpMethod.GET, HttpEntity.EMPTY, String.class);
    captureCookies(response);
  }

  /**
   * Signs in with the user's enrolled second factor (ADR-075), or throws if rejected. A user the
   * factory did not enrol signs in without a code, and the server decides what that means.
   */
  public void login(String identifier, String password) {
    ResponseEntity<String> response =
        post(
            "/api/v1/auth/login",
            new AuthPayload(identifier, password, TestUserFactory.nextTotpCode(identifier)));
    if (response.getStatusCode().value() != 200) {
      throw new IllegalStateException(
          "login failed for "
              + identifier
              + ": "
              + response.getStatusCode()
              + " "
              + response.getBody());
    }
    captureCookies(response);
  }

  public record AuthPayload(String identifier, String password, String totpCode) {}

  public <T> ResponseEntity<T> get(String path, Class<T> type) {
    return exchange(HttpMethod.GET, path, null, type);
  }

  public ResponseEntity<String> getRaw(String path) {
    return exchange(HttpMethod.GET, path, null, String.class);
  }

  public <T> ResponseEntity<T> post(String path, Object body, Class<T> type) {
    return exchange(HttpMethod.POST, path, body, type);
  }

  public ResponseEntity<String> post(String path, Object body) {
    return exchange(HttpMethod.POST, path, body, String.class);
  }

  public ResponseEntity<String> put(String path, Object body) {
    return exchange(HttpMethod.PUT, path, body, String.class);
  }

  public ResponseEntity<String> delete(String path) {
    return exchange(HttpMethod.DELETE, path, null, String.class);
  }

  public ResponseEntity<String> patch(String path, Object body) {
    return exchange(HttpMethod.PATCH, path, body, String.class);
  }

  /** A multipart upload with one file part and plain fields, CSRF and cookies as any request. */
  public ResponseEntity<String> upload(
      String path,
      String fileName,
      String contentType,
      byte[] content,
      java.util.Map<String, String> fields) {
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.MULTIPART_FORM_DATA);
    headers.setAccept(java.util.List.of(MediaType.APPLICATION_JSON));
    if (!cookies.isEmpty()) {
      headers.add(HttpHeaders.COOKIE, cookieHeader());
    }
    String xsrf = cookies.get("XSRF-TOKEN");
    if (xsrf != null) {
      headers.add("X-XSRF-TOKEN", xsrf);
    }
    HttpHeaders partHeaders = new HttpHeaders();
    partHeaders.setContentType(MediaType.parseMediaType(contentType));
    partHeaders.setContentDispositionFormData("file", fileName);
    org.springframework.util.LinkedMultiValueMap<String, Object> form =
        new org.springframework.util.LinkedMultiValueMap<>();
    form.add("file", new HttpEntity<>(content, partHeaders));
    fields.forEach(form::add);
    ResponseEntity<String> response =
        rest.exchange(path, HttpMethod.POST, new HttpEntity<>(form, headers), String.class);
    captureCookies(response);
    return response;
  }

  /**
   * A multipart POST with any parts (several files, plain fields), CSRF and cookies as any request.
   */
  public ResponseEntity<String> multipart(
      String path, org.springframework.util.MultiValueMap<String, Object> form) {
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.MULTIPART_FORM_DATA);
    headers.setAccept(java.util.List.of(MediaType.APPLICATION_JSON));
    if (!cookies.isEmpty()) {
      headers.add(HttpHeaders.COOKIE, cookieHeader());
    }
    String xsrf = cookies.get("XSRF-TOKEN");
    if (xsrf != null) {
      headers.add("X-XSRF-TOKEN", xsrf);
    }
    ResponseEntity<String> response =
        rest.exchange(path, HttpMethod.POST, new HttpEntity<>(form, headers), String.class);
    captureCookies(response);
    return response;
  }

  /** One file part for {@link #multipart}. */
  public static HttpEntity<byte[]> filePart(
      String field, String fileName, String type, byte[] content) {
    HttpHeaders partHeaders = new HttpHeaders();
    partHeaders.setContentType(MediaType.parseMediaType(type));
    partHeaders.setContentDispositionFormData(field, fileName);
    return new HttpEntity<>(content, partHeaders);
  }

  /** A GET that returns the body as bytes, for file downloads. */
  public ResponseEntity<byte[]> download(String path) {
    HttpHeaders headers = new HttpHeaders();
    if (!cookies.isEmpty()) {
      headers.add(HttpHeaders.COOKIE, cookieHeader());
    }
    return rest.exchange(path, HttpMethod.GET, new HttpEntity<>(null, headers), byte[].class);
  }

  public ProblemDetail problem(ResponseEntity<String> response) {
    try {
      return mapper.readValue(response.getBody(), ProblemDetail.class);
    } catch (Exception ex) {
      throw new IllegalStateException("Response is not problem+json: " + response.getBody(), ex);
    }
  }

  private <T> ResponseEntity<T> exchange(
      HttpMethod method, String path, Object body, Class<T> type) {
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    headers.setAccept(java.util.List.of(MediaType.APPLICATION_JSON));
    if (!cookies.isEmpty()) {
      headers.add(HttpHeaders.COOKIE, cookieHeader());
    }
    // Every mutating request carries the CSRF token; a missing one is itself a test case, built by
    // omitting the cookie from the jar explicitly.
    String xsrf = cookies.get("XSRF-TOKEN");
    if (xsrf != null && method != HttpMethod.GET) {
      headers.add("X-XSRF-TOKEN", xsrf);
    }

    ResponseEntity<T> response = rest.exchange(path, method, new HttpEntity<>(body, headers), type);
    captureCookies(response);
    return response;
  }

  private String cookieHeader() {
    return cookies.entrySet().stream()
        .map(e -> e.getKey() + "=" + e.getValue())
        .reduce((a, b) -> a + "; " + b)
        .orElse("");
  }

  private void captureCookies(ResponseEntity<?> response) {
    java.util.List<String> setCookies = response.getHeaders().get(HttpHeaders.SET_COOKIE);
    if (setCookies == null) {
      return;
    }
    for (String raw : setCookies) {
      String pair = raw.split(";", 2)[0];
      int idx = pair.indexOf('=');
      if (idx > 0) {
        cookies.put(pair.substring(0, idx).trim(), pair.substring(idx + 1).trim());
      }
    }
  }

  /** Exposes the session cookie value so a test can prove it was invalidated. */
  public Cookie sessionCookie() {
    return cookies.entrySet().stream()
        .filter(e -> e.getKey().contains("session"))
        .findFirst()
        .map(e -> new Cookie(e.getKey(), e.getValue()))
        .orElse(null);
  }

  public String cookie(String name) {
    return cookies.get(name);
  }
}
