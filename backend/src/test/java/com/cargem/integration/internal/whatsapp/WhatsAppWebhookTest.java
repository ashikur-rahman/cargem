package com.cargem.integration.internal.whatsapp;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.TestUserFactory;
import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.TestPropertySource;

/**
 * ADR-160: Meta's address check, the signature over the raw body, one row per call, and the status
 * for administrators with its permission and dealership scope.
 */
@Tag("security")
@ExtendWith(OutputCaptureExtension.class)
@TestPropertySource(
    properties = {
      "cargem.integration.whatsapp.enabled=true",
      "cargem.integration.whatsapp.app-secret=" + WhatsAppWebhookTest.SECRET,
      "cargem.integration.whatsapp.verify-token=" + WhatsAppWebhookTest.TOKEN,
      "cargem.integration.whatsapp.phone-number-id=" + WhatsAppWebhookTest.NUMBER
    })
class WhatsAppWebhookTest extends IntegrationTestBase {

  static final String SECRET = "test-app-secret-value";
  static final String TOKEN = "test-verify-token-value";
  static final String NUMBER = "100200300400500";

  private static final String HOOK = "/api/v1/webhooks/whatsapp";
  private static final String STATUS = "/api/v1/integrations/whatsapp/status";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  @BeforeEach
  void reset() {
    dealerships.removeAllButCargem();
    clear();
  }

  @AfterEach
  void tidy() {
    clear();
    dealerships.removeAllButCargem();
  }

  private void clear() {
    jdbc.execute(
        "TRUNCATE TABLE whatsapp_webhook_events, integration_ingestion, integration_connectors"
            + " CASCADE");
  }

  @Test
  @DisplayName("Meta gets its challenge back for our token only")
  void addressCheck() {
    ResponseEntity<String> good = verify("subscribe", TOKEN, "1158201444");
    assertThat(good.getStatusCode().value()).isEqualTo(200);
    assertThat(good.getBody()).isEqualTo("1158201444");
    assertThat(good.getHeaders().getContentType().isCompatibleWith(MediaType.TEXT_PLAIN)).isTrue();

    assertThat(verify("subscribe", "wrong", "1").getStatusCode().value()).isEqualTo(403);
    assertThat(verify("unsubscribe", TOKEN, "1").getStatusCode().value()).isEqualTo(403);
    assertThat(verify("subscribe", TOKEN, "<b>1</b>").getStatusCode().value()).isEqualTo(403);
    assertThat(rest.getForEntity(HOOK, String.class).getStatusCode().value()).isEqualTo(403);
  }

  @Test
  @DisplayName("a signed call is saved exactly as sent, without a session or cookie")
  void signedCallIsSaved() throws Exception {
    String body = message(NUMBER, "wamid.A", "Is the caf\\u00e9 car still there? \uD83D\uDE97");

    ResponseEntity<String> answer = post(body, sign(body, SECRET));

    assertThat(answer.getStatusCode().value()).isEqualTo(200);
    assertThat(answer.getHeaders().get(HttpHeaders.SET_COOKIE)).isNull();
    assertThat(
            jdbc.queryForMap(
                "SELECT e.body, e.state, d.code FROM whatsapp_webhook_events e"
                    + " JOIN dealerships d ON d.id = e.dealership_id"))
        .containsEntry("body", body)
        .containsEntry("state", "RECEIVED")
        .containsEntry("code", "CARGEM");
  }

  @Test
  @DisplayName("a forged, changed, unsigned or unreadable call is refused and nothing is saved")
  void forgedCallsAreRefused() throws Exception {
    String body = message(NUMBER, "wamid.F", "Hello");
    String good = sign(body, SECRET);

    assertThat(post(body, null)).satisfies(this::forbidden);
    assertThat(post(body, "")).satisfies(this::forbidden);
    assertThat(post(body, sign(body, "another-secret"))).satisfies(this::forbidden);
    assertThat(post(body + " ", good)).satisfies(this::forbidden);
    assertThat(post(body, good.substring(0, good.length() - 2))).satisfies(this::forbidden);
    assertThat(post(body, "sha256=" + "z".repeat(64))).satisfies(this::forbidden);
    assertThat(post(body, good.replace("sha256=", "sha1="))).satisfies(this::forbidden);
    assertThat(post("not json", sign("not json", SECRET)).getStatusCode().value()).isEqualTo(400);

    assertThat(saved()).isZero();
  }

  @Test
  @DisplayName("the same call twice, one after the other or at once, is one row")
  void repeatedCallIsOneRow() throws Exception {
    String body = message(NUMBER, "wamid.R", "Hello");
    String signature = sign(body, SECRET);
    List<CompletableFuture<Integer>> calls = new ArrayList<>();
    for (int i = 0; i < 8; i++) {
      calls.add(CompletableFuture.supplyAsync(() -> post(body, signature).getStatusCode().value()));
    }
    for (CompletableFuture<Integer> call : calls) {
      assertThat(call.get()).isEqualTo(200);
    }
    assertThat(post(body, signature).getStatusCode().value()).isEqualTo(200);

    assertThat(saved()).isEqualTo(1);
  }

  @Test
  @DisplayName("a call for a number that isn't ours is kept apart; one about the account is not")
  void unknownNumber() throws Exception {
    String other = message("999999999999", "wamid.O", "Hello");
    String account =
        "{\"object\":\"whatsapp_business_account\",\"entry\":[{\"id\":\"1\",\"changes\":"
            + "[{\"field\":\"message_template_status_update\",\"value\":{\"event\":\"APPROVED\"}}]}]}";
    String page = "{\"object\":\"page\",\"entry\":[]}";

    for (String body : List.of(other, account, page)) {
      assertThat(post(body, sign(body, SECRET)).getStatusCode().value()).isEqualTo(200);
    }

    assertThat(
            jdbc.queryForList(
                "SELECT state FROM whatsapp_webhook_events ORDER BY id", String.class))
        .containsExactly("UNKNOWN_NUMBER", "RECEIVED");
  }

  @Test
  @DisplayName("only GET and POST exist at the address, and it opens nothing else")
  void nothingElseIsOpen() throws Exception {
    String body = message(NUMBER, "wamid.V", "Hello");
    HttpHeaders headers = headers(sign(body, SECRET));
    for (HttpMethod verb : List.of(HttpMethod.PUT, HttpMethod.DELETE)) {
      assertThat(
              rest.exchange(HOOK, verb, new HttpEntity<>(bytes(body), headers), String.class)
                  .getStatusCode()
                  .value())
          .isEqualTo(403);
    }
    // Beside and below the address the ordinary rules hold: sign-in and CSRF.
    for (String path : List.of(HOOK + "/x", "/api/v1/webhooks/other", STATUS)) {
      assertThat(
              rest.exchange(
                      path, HttpMethod.POST, new HttpEntity<>(bytes(body), headers), String.class)
                  .getStatusCode()
                  .value())
          .isIn(401, 403);
    }
    assertThat(saved()).isZero();
  }

  @Test
  @DisplayName("the log never holds a message, a phone number, the secret or the token")
  void nothingPrivateIsLogged(CapturedOutput output) throws Exception {
    String body = message(NUMBER, "wamid.L", "Very private words");
    post(body, sign(body, SECRET));
    post(body, sign(body, "another-secret"));
    verify("subscribe", TOKEN, "1");
    verify("subscribe", "wrong-token-value", "1");

    assertThat(output.getAll())
        .contains("WhatsApp webhook: saved")
        .doesNotContain("Very private words")
        .doesNotContain("447700900123")
        .doesNotContain(SECRET)
        .doesNotContain(TOKEN)
        .doesNotContain("wrong-token-value");
  }

  @Test
  @DisplayName("administrators see the connection, without a secret; others and visitors don't")
  void status() throws Exception {
    verify("subscribe", TOKEN, "1");
    String body = message(NUMBER, "wamid.S", "Hello");
    post(body, sign(body, SECRET));
    post(body, null);
    int run = RUN.incrementAndGet();

    ResponseEntity<String> answer =
        as("wa.admin" + run + "@example.test", "SYSTEM_ADMIN").getRaw(STATUS);

    assertThat(answer.getStatusCode().value()).isEqualTo(200);
    assertThat(answer.getBody()).doesNotContain(SECRET).doesNotContain(TOKEN);
    JsonNode s = mapper.readTree(answer.getBody());
    assertThat(s.get("available").asBoolean()).isTrue();
    assertThat(s.get("configured").asBoolean()).isTrue();
    assertThat(s.get("receiving").asBoolean()).isTrue();
    assertThat(s.get("phoneNumberId").asText()).isEqualTo(NUMBER);
    assertThat(s.get("callbackPath").asText()).isEqualTo(HOOK);
    assertThat(s.hasNonNull("verifiedAt")).isTrue();
    assertThat(s.hasNonNull("lastReceivedAt")).isTrue();
    assertThat(s.get("received").asLong()).isEqualTo(1);
    assertThat(s.get("refused").asLong()).isPositive();

    assertThat(
            as("wa.sales" + run + "@example.test", "SALES_EXECUTIVE")
                .getRaw(STATUS)
                .getStatusCode()
                .value())
        .isEqualTo(403);
    assertThat(asAnonymous().getRaw(STATUS).getStatusCode().value()).isIn(401, 403);
  }

  @Test
  @DisplayName("another dealership's administrator is told nothing about ours")
  void statusOfAnotherDealership() throws Exception {
    SecondDealership.Ids other = dealerships.create();
    String email = "wa.other" + RUN.incrementAndGet() + "@example.test";
    users.createActiveIn(other.id(), email, "SYSTEM_ADMIN");
    var admin = asAnonymous();
    admin.login(email, TestUserFactory.PASSWORD);

    JsonNode s = mapper.readTree(admin.getRaw(STATUS).getBody());

    assertThat(s.get("available").asBoolean()).isFalse();
    assertThat(s.toString()).doesNotContain(NUMBER);
  }

  private void forbidden(ResponseEntity<String> answer) {
    assertThat(answer.getStatusCode().value()).isEqualTo(403);
  }

  private int saved() {
    return jdbc.queryForObject("SELECT count(*) FROM whatsapp_webhook_events", Integer.class);
  }

  private ResponseEntity<String> verify(String mode, String token, String challenge) {
    return rest.getForEntity(
        HOOK + "?hub.mode={m}&hub.verify_token={t}&hub.challenge={c}",
        String.class,
        mode,
        token,
        challenge);
  }

  private ResponseEntity<String> post(String body, String signature) {
    return rest.exchange(
        HOOK, HttpMethod.POST, new HttpEntity<>(bytes(body), headers(signature)), String.class);
  }

  private static HttpHeaders headers(String signature) {
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    if (signature != null) {
      headers.set("X-Hub-Signature-256", signature);
    }
    return headers;
  }

  private static byte[] bytes(String body) {
    return body.getBytes(StandardCharsets.UTF_8);
  }

  static String sign(String body, String secret) throws Exception {
    Mac mac = Mac.getInstance("HmacSHA256");
    mac.init(new SecretKeySpec(bytes(secret), "HmacSHA256"));
    return "sha256=" + HexFormat.of().formatHex(mac.doFinal(bytes(body)));
  }

  /** The shape of a text message in Meta's documentation. */
  static String message(String phoneNumberId, String id, String text) {
    return """
        {"object":"whatsapp_business_account","entry":[{"id":"1","changes":[{"field":"messages",\
        "value":{"messaging_product":"whatsapp","metadata":{"display_phone_number":"15550001111",\
        "phone_number_id":"%s"},"contacts":[{"profile":{"name":"Robin"},"wa_id":"447700900123"}],\
        "messages":[{"from":"447700900123","id":"%s","timestamp":"1767110400","type":"text",\
        "text":{"body":"%s"}}]}}]}]}"""
        .formatted(phoneNumberId, id, text);
  }
}
