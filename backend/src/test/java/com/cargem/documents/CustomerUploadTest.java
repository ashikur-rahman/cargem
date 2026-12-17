package com.cargem.documents;

import static org.assertj.core.api.Assertions.assertThat;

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

/**
 * Phase 4: staff ask for documents, the customer uploads them through a link, and a verifier opens,
 * accepts or rejects them (UPL-R-1..9, ADR-124; EP-DOC-023..026, 029, 030; EP-FILE-005).
 */
@Tag("security")
class CustomerUploadTest extends IntegrationTestBase {

  private static final String LEADS = "/api/v1/crm/leads";
  private static final String CUSTOMERS = "/api/v1/crm/customers/";
  private static final String PUBLIC = "/api/v1/public/document-requests/";
  private static final String SECRET = "GPS-51.5072N-0.1276W-SECRET";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  private int run;
  private HttpSession seller;
  private HttpSession manager;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute("TRUNCATE TABLE leads, customers RESTART IDENTITY CASCADE");
    jdbc.execute("TRUNCATE TABLE document_templates CASCADE");
    run = RUN.incrementAndGet();
    seller = as("up.seller" + run + "@example.test", "SALES_EXECUTIVE");
    manager = as("up.manager" + run + "@example.test", "SALES_MANAGER");
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  private JsonNode ok(ResponseEntity<String> r) throws Exception {
    assertThat(r.getStatusCode().value()).as(r.getBody()).isIn(200, 201);
    return mapper.readTree(r.getBody());
  }

  /** A lead of the seller's, and its customer's public id. */
  private String[] lead() throws Exception {
    String lead =
        ok(seller.post(
                LEADS,
                Map.of(
                    "firstName",
                    "Ada",
                    "lastName",
                    "Lovelace" + run,
                    "email",
                    "ada" + run + "@example.test",
                    "phone",
                    "0779599" + String.format("%04d", run),
                    "sourceCode",
                    "CARGURUS")))
            .get("publicId")
            .asText();
    String customer =
        ok(seller.getRaw(LEADS + "/" + lead + "/documents")).get("customerPublicId").asText();
    return new String[] {lead, customer};
  }

  private JsonNode request(String[] lead, List<String> types) throws Exception {
    return ok(
        seller.post(
            CUSTOMERS + lead[1] + "/document-requests",
            Map.of("leadPublicId", lead[0], "types", types, "channel", "LINK")));
  }

  private static String token(JsonNode issued) {
    String link = issued.get("link").asText();
    return link.substring(link.indexOf("/u/") + 3);
  }

  /** A real JPEG with an EXIF block carrying a GPS-like marker after the start-of-image. */
  private static byte[] jpegWithExif() throws Exception {
    BufferedImage image = new BufferedImage(40, 30, BufferedImage.TYPE_INT_RGB);
    var g = image.getGraphics();
    g.setColor(Color.ORANGE);
    g.fillRect(0, 0, 40, 30);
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

  private static boolean contains(byte[] haystack, String needle) {
    return new String(haystack, StandardCharsets.ISO_8859_1).contains(needle);
  }

  @Test
  @DisplayName("a customer uploads through the link; the photo is cleaned; a verifier accepts it")
  void requestUploadReviewAccept() throws Exception {
    String[] lead = lead();
    JsonNode issued = request(lead, List.of("DRIVING_LICENCE_FRONT", "PROOF_OF_ADDRESS"));
    assertThat(issued.get("request").get("items")).hasSize(2);
    String token = token(issued);

    HttpSession customer = asAnonymous();
    JsonNode page = ok(customer.getRaw(PUBLIC + token));
    assertThat(page.get("items")).hasSize(2);
    assertThat(page.get("items").get(0).get("status").asText()).isEqualTo("NEEDED");
    String licence = page.get("items").get(0).get("publicId").asText();
    String address = page.get("items").get(1).get("publicId").asText();

    byte[] photo = jpegWithExif();
    assertThat(contains(photo, SECRET)).isTrue();
    JsonNode after =
        ok(
            customer.upload(
                PUBLIC + token + "/files",
                "../../etc/licence.jpg",
                "image/jpeg",
                photo,
                Map.of("item", licence)));
    assertThat(after.get("items").get(0).get("status").asText()).isEqualTo("RECEIVED");

    // The salesperson's lead hears about it.
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM lead_messages WHERE body LIKE 'The customer uploaded%'",
                Long.class))
        .isEqualTo(1);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE action = 'DOCUMENT_UPLOADED'", Long.class))
        .isEqualTo(1);

    JsonNode uploads = ok(manager.getRaw(CUSTOMERS + lead[1] + "/uploads"));
    assertThat(uploads.get("filesRestricted").asBoolean()).isFalse();
    assertThat(uploads.get("canVerify").asBoolean()).isTrue();
    JsonNode file = uploads.get("files").get(0);
    assertThat(file.get("status").asText()).isEqualTo("UPLOADED");
    // The name never reaches the file system and loses its path.
    assertThat(file.get("fileName").asText()).isEqualTo(".._.._etc_licence.jpg");
    String fileId = file.get("publicId").asText();

    // Accepting an unopened file is refused: it must be looked at first.
    Map<String, Object> accept =
        Map.of("action", "ACCEPT", "version", file.get("version").asLong());
    assertThat(
            manager
                .post("/api/v1/customer-files/" + fileId + "/review", accept)
                .getStatusCode()
                .value())
        .isEqualTo(422);

    String stored =
        jdbc.queryForObject(
            "SELECT sf.public_id::text FROM customer_files cf JOIN stored_files sf"
                + " ON sf.id = cf.file_id WHERE cf.public_id = ?::uuid",
            String.class,
            fileId);
    ResponseEntity<byte[]> download = manager.download("/api/v1/files/" + stored);
    assertThat(download.getStatusCode().value()).isEqualTo(200);
    HttpHeaders h = download.getHeaders();
    assertThat(h.getFirst(HttpHeaders.CONTENT_DISPOSITION)).startsWith("attachment");
    assertThat(h.getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
    assertThat(h.getFirst(HttpHeaders.CACHE_CONTROL)).contains("no-store");
    byte[] served = download.getBody();
    assertThat(served).isNotNull();
    assertThat(ImageIO.read(new java.io.ByteArrayInputStream(served))).isNotNull();
    assertThat(contains(served, SECRET)).as("EXIF stripped").isFalse();
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE action = 'CUSTOMER_FILE_VIEWED'",
                Long.class))
        .isEqualTo(1);

    JsonNode opened = ok(manager.getRaw(CUSTOMERS + lead[1] + "/uploads")).get("files").get(0);
    assertThat(opened.get("status").asText()).isEqualTo("UNDER_REVIEW");
    JsonNode accepted =
        ok(
            manager.post(
                "/api/v1/customer-files/" + fileId + "/review",
                Map.of("action", "ACCEPT", "version", opened.get("version").asLong())));
    assertThat(accepted.get("status").asText()).isEqualTo("ACCEPTED");
    assertThat(accepted.get("reviewedByName").asText()).isNotBlank();

    // The other item is still needed, so the request stays open; the customer sees it accepted.
    JsonNode again = ok(customer.getRaw(PUBLIC + token));
    assertThat(again.get("open").asBoolean()).isTrue();
    assertThat(again.get("items").get(0).get("status").asText()).isEqualTo("ACCEPTED");
    assertThat(again.get("items").get(1).get("publicId").asText()).isEqualTo(address);
  }

  @Test
  @DisplayName("a file that is not a JPEG, PNG or PDF is refused by its bytes, whatever its name")
  void magicBytes() throws Exception {
    String[] lead = lead();
    String token = token(request(lead, List.of("PROOF_OF_ADDRESS")));
    HttpSession customer = asAnonymous();
    String item = ok(customer.getRaw(PUBLIC + token)).get("items").get(0).get("publicId").asText();

    byte[] html = "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8);
    ResponseEntity<String> refused =
        customer.upload(
            PUBLIC + token + "/files", "bill.pdf", "application/pdf", html, Map.of("item", item));
    assertThat(refused.getStatusCode().value()).isEqualTo(400);
    assertThat(refused.getBody()).contains("UNSUPPORTED_FILE_TYPE");
    // A JPEG signature with nothing readable behind it is refused too.
    byte[] fake = new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3, 4, 5};
    assertThat(
            customer
                .upload(
                    PUBLIC + token + "/files", "a.jpg", "image/jpeg", fake, Map.of("item", item))
                .getStatusCode()
                .value())
        .isEqualTo(400);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM customer_files", Long.class)).isZero();

    byte[] pdf = "%PDF-1.4\n1 0 obj<<>>endobj\ntrailer<<>>\n%%EOF".getBytes(StandardCharsets.UTF_8);
    ok(
        customer.upload(
            PUBLIC + token + "/files", "bill", "application/pdf", pdf, Map.of("item", item)));
    assertThat(
            jdbc.queryForObject(
                "SELECT mime_detected FROM stored_files ORDER BY id DESC LIMIT 1", String.class))
        .isEqualTo("application/pdf");
  }

  @Test
  @DisplayName("a rejection tells the customer why and lets them send it again")
  void rejectAndResend() throws Exception {
    String[] lead = lead();
    String token = token(request(lead, List.of("DRIVING_LICENCE_BACK")));
    HttpSession customer = asAnonymous();
    String item = ok(customer.getRaw(PUBLIC + token)).get("items").get(0).get("publicId").asText();
    ok(
        customer.upload(
            PUBLIC + token + "/files",
            "back.jpg",
            "image/jpeg",
            jpegWithExif(),
            Map.of("item", item)));

    JsonNode file = ok(manager.getRaw(CUSTOMERS + lead[1] + "/uploads")).get("files").get(0);
    String stored =
        jdbc.queryForObject(
            "SELECT public_id::text FROM stored_files ORDER BY id DESC LIMIT 1", String.class);
    manager.download("/api/v1/files/" + stored);
    long version =
        ok(manager.getRaw(CUSTOMERS + lead[1] + "/uploads"))
            .get("files")
            .get(0)
            .get("version")
            .asLong();
    String review = "/api/v1/customer-files/" + file.get("publicId").asText() + "/review";
    assertThat(
            manager
                .post(review, Map.of("action", "REJECT", "version", version))
                .getStatusCode()
                .value())
        .isEqualTo(422);
    JsonNode rejected =
        ok(
            manager.post(
                review,
                Map.of(
                    "action",
                    "REJECT",
                    "reason",
                    "UNREADABLE",
                    "note",
                    "blurred",
                    "version",
                    version)));
    assertThat(rejected.get("status").asText()).isEqualTo("REJECTED");

    JsonNode page = ok(customer.getRaw(PUBLIC + token));
    JsonNode shown = page.get("items").get(0);
    assertThat(shown.get("status").asText()).isEqualTo("SEND_AGAIN");
    assertThat(shown.get("rejectReason").asText()).isEqualTo("The document could not be read");
    assertThat(page.toString()).doesNotContain("blurred");
    ok(
        customer.upload(
            PUBLIC + token + "/files",
            "back2.jpg",
            "image/jpeg",
            jpegWithExif(),
            Map.of("item", item)));
  }

  @Test
  @DisplayName(
      "who may see uploads: not a receptionist, not another salesperson, not another dealership")
  void accessRules() throws Exception {
    String[] lead = lead();
    String token = token(request(lead, List.of("OTHER")));
    HttpSession customer = asAnonymous();
    String item = ok(customer.getRaw(PUBLIC + token)).get("items").get(0).get("publicId").asText();
    ok(
        customer.upload(
            PUBLIC + token + "/files",
            "x.jpg",
            "image/jpeg",
            jpegWithExif(),
            Map.of("item", item)));
    String stored =
        jdbc.queryForObject(
            "SELECT public_id::text FROM stored_files ORDER BY id DESC LIMIT 1", String.class);
    String fileId = jdbc.queryForObject("SELECT public_id::text FROM customer_files", String.class);

    // The seller sees the file on their own customer but may not verify it.
    JsonNode own = ok(seller.getRaw(CUSTOMERS + lead[1] + "/uploads"));
    assertThat(own.get("files")).hasSize(1);
    assertThat(own.get("canVerify").asBoolean()).isFalse();
    assertThat(seller.download("/api/v1/files/" + stored).getStatusCode().value()).isEqualTo(200);
    assertThat(
            seller
                .post(
                    "/api/v1/customer-files/" + fileId + "/review",
                    Map.of("action", "ACCEPT", "version", 0))
                .getStatusCode()
                .value())
        .isEqualTo(403);
    // A seller opening the file does not start the review.
    assertThat(jdbc.queryForObject("SELECT status FROM customer_files", String.class))
        .isEqualTo("UPLOADED");

    HttpSession receptionist = as("up.rec" + run + "@example.test", "RECEPTIONIST");
    JsonNode restricted = ok(receptionist.getRaw(CUSTOMERS + lead[1] + "/uploads"));
    assertThat(restricted.get("filesRestricted").asBoolean()).isTrue();
    assertThat(restricted.path("files").isMissingNode()).isTrue();
    assertThat(receptionist.download("/api/v1/files/" + stored).getStatusCode().value())
        .isEqualTo(403);

    HttpSession otherSeller = as("up.other" + run + "@example.test", "SALES_EXECUTIVE");
    assertThat(otherSeller.download("/api/v1/files/" + stored).getStatusCode().value())
        .isEqualTo(404);

    var other = dealerships.create();
    users.createActiveIn(other.id(), "up.theirs" + run + "@example.test", "SALES_MANAGER");
    HttpSession theirs = new HttpSession(rest, mapper);
    theirs.login("up.theirs" + run + "@example.test", TestUserFactory.PASSWORD);
    assertThat(theirs.download("/api/v1/files/" + stored).getStatusCode().value()).isEqualTo(404);
    assertThat(
            theirs
                .post(
                    "/api/v1/customer-files/" + fileId + "/review",
                    Map.of("action", "ACCEPT", "version", 0))
                .getStatusCode()
                .value())
        .isEqualTo(404);
    assertThat(theirs.getRaw(CUSTOMERS + lead[1] + "/uploads").getStatusCode().value())
        .isEqualTo(404);
  }

  @Test
  @DisplayName("a cancelled request's link stops working")
  void cancel() throws Exception {
    String[] lead = lead();
    JsonNode issued = request(lead, List.of("PROOF_OF_ADDRESS"));
    String requestId = issued.get("request").get("publicId").asText();
    JsonNode cancelled =
        ok(
            seller.post(
                "/api/v1/document-requests/" + requestId + "/cancel",
                Map.of("reason", "Not needed")));
    assertThat(cancelled.get("status").asText()).isEqualTo("CANCELLED");
    assertThat(asAnonymous().getRaw(PUBLIC + token(issued)).getStatusCode().value()).isEqualTo(400);
  }
}
