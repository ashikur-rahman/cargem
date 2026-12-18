package com.cargem.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.TestUserFactory;
import com.fasterxml.jackson.databind.JsonNode;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

/** Files sent with chat messages (ADR-131, TST-CHAT-007). */
@Tag("integration")
class ChatAttachmentTest extends IntegrationTestBase {

  private static final String CHAT = "/api/v1/chat";
  private static final AtomicInteger RUN = new AtomicInteger();
  private static final String SECRET = "GPS-51.5072N-0.1276W";
  private static final byte[] PDF =
      "%PDF-1.4\n1 0 obj<<>>endobj\ntrailer<<>>\n%%EOF".getBytes(StandardCharsets.UTF_8);

  @Autowired private SecondDealership dealerships;

  private record Who(long id, HttpSession session) {}

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  private Who person(String name, String role) {
    String email = name + RUN.incrementAndGet() + "@example.test";
    long id = users.createActive(email, role).getId();
    HttpSession s = asAnonymous();
    s.login(email, TestUserFactory.PASSWORD);
    return new Who(id, s);
  }

  private JsonNode json(ResponseEntity<String> r) throws Exception {
    assertThat(r.getStatusCode().value()).as(r.getBody()).isBetween(200, 299);
    return mapper.readTree(r.getBody());
  }

  private long group(Who manager, Who... members) throws Exception {
    List<Long> ids = java.util.Arrays.stream(members).map(Who::id).toList();
    return json(manager
            .session()
            .post(CHAT + "/groups", Map.of("name", "Handovers", "memberIds", ids)))
        .get("id")
        .asLong();
  }

  /** A real JPEG with an EXIF block carrying a GPS-like marker. */
  private static byte[] jpegWithExif() throws Exception {
    BufferedImage image = new BufferedImage(60, 40, BufferedImage.TYPE_INT_RGB);
    var g = image.getGraphics();
    g.setColor(Color.BLUE);
    g.fillRect(0, 0, 60, 40);
    ByteArrayOutputStream plain = new ByteArrayOutputStream();
    ImageIO.write(image, "jpg", plain);
    byte[] jpeg = plain.toByteArray();
    byte[] payload = ("Exif\0\0" + SECRET).getBytes(StandardCharsets.ISO_8859_1);
    int len = payload.length + 2;
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    out.write(jpeg, 0, 2);
    out.write(new byte[] {(byte) 0xFF, (byte) 0xE1, (byte) (len >> 8), (byte) len});
    out.write(payload);
    out.write(jpeg, 2, jpeg.length - 2);
    return out.toByteArray();
  }

  private static MultiValueMap<String, Object> form(String body, UUID clientId) {
    MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
    if (body != null) {
      form.add("body", body);
    }
    form.add("clientId", clientId.toString());
    return form;
  }

  private long count(String table) {
    Long n = jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class);
    return n == null ? 0 : n;
  }

  @Test
  @DisplayName(
      "a photo and a PDF go with a message; the photo is cleaned; members open them, audited")
  void sendAndOpen() throws Exception {
    Who manager = person("att.mgr", "SALES_MANAGER");
    Who exec = person("att.exec", "SALES_EXECUTIVE");
    long g = group(manager, exec);

    UUID clientId = UUID.randomUUID();
    MultiValueMap<String, Object> form = form(null, clientId);
    form.add("files", HttpSession.filePart("files", "car.jpg", "image/jpeg", jpegWithExif()));
    form.add("files", HttpSession.filePart("files", "invoice.pdf", "application/pdf", PDF));
    JsonNode sent =
        json(manager.session().multipart(CHAT + "/conversations/" + g + "/messages", form));
    assertThat(sent.get("body").asText()).isEmpty();
    JsonNode files = sent.get("attachments");
    assertThat(files).hasSize(2);
    assertThat(files.get(0).get("fileName").asText()).isEqualTo("car.jpg");
    assertThat(files.get(0).get("image").asBoolean()).isTrue();
    assertThat(files.get(1).get("mimeType").asText()).isEqualTo("application/pdf");

    // The same clientId again stores one message and its files once.
    MultiValueMap<String, Object> again = form(null, clientId);
    again.add("files", HttpSession.filePart("files", "car.jpg", "image/jpeg", jpegWithExif()));
    json(manager.session().multipart(CHAT + "/conversations/" + g + "/messages", again));
    assertThat(count("chat_attachments")).isEqualTo(2);

    // The executive sees the files on the message and opens the photo: no EXIF left, audited.
    JsonNode messages =
        json(exec.session().getRaw(CHAT + "/conversations/" + g + "/messages")).get("messages");
    String photo = messages.get(0).get("attachments").get(0).get("id").asText();
    ResponseEntity<byte[]> opened = exec.session().download(CHAT + "/attachments/" + photo);
    assertThat(opened.getStatusCode().value()).isEqualTo(200);
    assertThat(new String(opened.getBody(), StandardCharsets.ISO_8859_1)).doesNotContain(SECRET);
    assertThat(opened.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
        .startsWith("attachment");
    assertThat(opened.getHeaders().getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
    assertThat(opened.getHeaders().getCacheControl()).contains("no-store");
    Long audited =
        jdbc.queryForObject(
            "SELECT count(*) FROM audit_logs WHERE action = 'CHAT_ATTACHMENT_OPENED' AND actor_user_id = ?",
            Long.class,
            exec.id());
    assertThat(audited).isEqualTo(1L);

    // Monitoring opens any file, audited; a Sales Manager may not use the monitoring path.
    Who admin = person("att.admin", "SYSTEM_ADMIN");
    assertThat(
            admin
                .session()
                .download(CHAT + "/monitor/attachments/" + photo)
                .getStatusCode()
                .value())
        .isEqualTo(200);
    Long monitored =
        jdbc.queryForObject(
            "SELECT count(*) FROM audit_logs WHERE action = 'CHAT_CONVERSATION_MONITORED' AND actor_user_id = ?",
            Long.class,
            admin.id());
    assertThat(monitored).isEqualTo(1L);
    assertThat(
            manager
                .session()
                .download(CHAT + "/monitor/attachments/" + photo)
                .getStatusCode()
                .value())
        .isEqualTo(403);

    // Files are as permanent as messages.
    assertThatThrownBy(() -> jdbc.update("DELETE FROM chat_attachments"))
        .hasMessageContaining("permanent");
    assertThatThrownBy(() -> jdbc.update("UPDATE chat_attachments SET position = 5"))
        .hasMessageContaining("permanent");
  }

  @Test
  @DisplayName(
      "a wrong type, more than five files or an oversized file is refused and nothing is stored")
  void refusals() throws Exception {
    Who manager = person("att.mgr", "SALES_MANAGER");
    Who exec = person("att.exec", "SALES_EXECUTIVE");
    long g = group(manager, exec);
    String path = CHAT + "/conversations/" + g + "/messages";
    long messagesBefore = count("chat_messages");

    MultiValueMap<String, Object> exe = form("see this", UUID.randomUUID());
    exe.add(
        "files",
        HttpSession.filePart(
            "files",
            "photo.jpg",
            "image/jpeg",
            "MZ not an image".getBytes(StandardCharsets.UTF_8)));
    assertThat(manager.session().problem(manager.session().multipart(path, exe)).code())
        .isEqualTo("UNSUPPORTED_FILE_TYPE");

    MultiValueMap<String, Object> six = form("six", UUID.randomUUID());
    for (int i = 0; i < 6; i++) {
      six.add("files", HttpSession.filePart("files", "f" + i + ".pdf", "application/pdf", PDF));
    }
    assertThat(manager.session().problem(manager.session().multipart(path, six)).code())
        .isEqualTo("VALIDATION_FAILED");

    byte[] big = new byte[11 * 1024 * 1024];
    System.arraycopy(PDF, 0, big, 0, PDF.length);
    MultiValueMap<String, Object> large = form("big", UUID.randomUUID());
    large.add("files", HttpSession.filePart("files", "big.pdf", "application/pdf", big));
    assertThat(manager.session().problem(manager.session().multipart(path, large)).code())
        .isEqualTo("FILE_TOO_LARGE");

    // Neither text nor files.
    assertThat(
            manager
                .session()
                .problem(manager.session().multipart(path, form("  ", UUID.randomUUID())))
                .code())
        .isEqualTo("VALIDATION_FAILED");

    assertThat(count("chat_messages")).isEqualTo(messagesBefore);
    assertThat(count("chat_attachments")).isZero();
  }

  @Test
  @DisplayName(
      "an outsider, a removed member for later files, and another dealership cannot open a file")
  void whoMayOpen() throws Exception {
    Who manager = person("att.mgr", "SALES_MANAGER");
    Who exec = person("att.exec", "SALES_EXECUTIVE");
    Who outsider = person("att.out", "SALES_EXECUTIVE");
    long g = group(manager, exec);
    String path = CHAT + "/conversations/" + g + "/messages";

    MultiValueMap<String, Object> first = form("before", UUID.randomUUID());
    first.add("files", HttpSession.filePart("files", "a.pdf", "application/pdf", PDF));
    String before =
        json(manager.session().multipart(path, first)).get("attachments").get(0).get("id").asText();

    assertThat(outsider.session().download(CHAT + "/attachments/" + before).getStatusCode().value())
        .isEqualTo(404);

    json(manager.session().delete(CHAT + "/groups/" + g + "/members/" + exec.id()));
    MultiValueMap<String, Object> later = form("after", UUID.randomUUID());
    later.add("files", HttpSession.filePart("files", "b.pdf", "application/pdf", PDF));
    String after =
        json(manager.session().multipart(path, later)).get("attachments").get(0).get("id").asText();
    assertThat(exec.session().download(CHAT + "/attachments/" + before).getStatusCode().value())
        .isEqualTo(200);
    assertThat(exec.session().download(CHAT + "/attachments/" + after).getStatusCode().value())
        .isEqualTo(404);
    // A removed member cannot send files either.
    MultiValueMap<String, Object> fromExec = form("hi", UUID.randomUUID());
    fromExec.add("files", HttpSession.filePart("files", "c.pdf", "application/pdf", PDF));
    assertThat(exec.session().problem(exec.session().multipart(path, fromExec)).code())
        .isEqualTo("CHAT_NOT_A_MEMBER");

    SecondDealership.Ids other = dealerships.create();
    String email = "att.other" + RUN.incrementAndGet() + "@example.test";
    users.createActiveIn(other.id(), email, "SYSTEM_ADMIN");
    HttpSession foreign = asAnonymous();
    foreign.login(email, TestUserFactory.PASSWORD);
    assertThat(foreign.download(CHAT + "/attachments/" + before).getStatusCode().value())
        .isEqualTo(404);
    assertThat(foreign.download(CHAT + "/monitor/attachments/" + before).getStatusCode().value())
        .isEqualTo(404);
  }
}
