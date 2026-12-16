package com.cargem.integration.internal.email;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.integration.internal.email.LeadEmailParsers.ParsedEnquiry;
import java.io.IOException;
import java.io.InputStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * One test per lead email format, on anonymised fixtures (LEAD_EMAIL_FORMATS_2026-12-15, INT-R-34).
 * The fixtures copy each sender's layout and encoding; every person in them is invented.
 */
class LeadEmailParsersTest {

  @Test
  @DisplayName("Auto Trader: first name and registration only; the masked surname is not kept")
  void autotrader() throws Exception {
    ParsedEnquiry e = parsed("autotrader-online.eml");
    assertThat(e.leadSourceCode()).isEqualTo("AUTOTRADER");
    assertThat(e.formatKey()).isEqualTo("AUTOTRADER_ONLINE");
    assertThat(e.firstName()).isEqualTo("Riley");
    assertThat(e.lastName()).isNull();
    assertThat(e.vrm()).isEqualTo("FX21ATR");
    assertThat(e.email()).isNull();
    assertThat(e.phone()).isNull();
    assertThat(e.message()).contains("Reservation request").contains("£18,995");
  }

  @Test
  @DisplayName("CarGurus web lead: the customer's name, not the seller's; tracking links removed")
  void cargurusWeb() throws Exception {
    ParsedEnquiry e = parsed("cargurus-web.eml");
    assertThat(e.formatKey()).isEqualTo("CARGURUS_WEB");
    assertThat(e.firstName()).isEqualTo("Alex");
    assertThat(e.lastName()).isEqualTo("Fixture");
    assertThat(e.email()).isEqualTo("alex.fixture@example.com");
    assertThat(e.phone()).isEqualTo("07700900101");
    assertThat(e.vrm()).isEqualTo("FX22CGW");
    assertThat(e.businessRef()).isEqualTo("TX-FIXTURE-0001");
    assertThat(e.message()).doesNotContain("tracking.example").contains("£13,354");
  }

  @Test
  @DisplayName("CarGurus phone lead: a phone and a registration, no name")
  void cargurusPhone() throws Exception {
    ParsedEnquiry e = parsed("cargurus-phone.eml");
    assertThat(e.formatKey()).isEqualTo("CARGURUS_PHONE");
    assertThat(e.phone()).isEqualTo("07700900102");
    assertThat(e.vrm()).isEqualTo("FX19CGP");
    assertThat(e.firstName()).isNull();
  }

  @Test
  @DisplayName("Carwow web enquiry (base64): name, E.164 phone, email, registration, offer id")
  void carwowWeb() throws Exception {
    ParsedEnquiry e = parsed("carwow-web.eml");
    assertThat(e.leadSourceCode()).isEqualTo("CARWOW");
    assertThat(e.formatKey()).isEqualTo("CARWOW_WEB");
    assertThat(e.firstName()).isEqualTo("Jordan");
    assertThat(e.lastName()).isEqualTo("Sample-Smith");
    assertThat(e.phone()).isEqualTo("+447700900103");
    assertThat(e.email()).isEqualTo("jordan.sample@example.com");
    assertThat(e.vrm()).isEqualTo("FX69CWW");
    assertThat(e.businessRef()).isEqualTo("20000001");
  }

  @Test
  @DisplayName("Carwow inbound call: a phone number and nothing else")
  void carwowCall() throws Exception {
    ParsedEnquiry e = parsed("carwow-call.eml");
    assertThat(e.formatKey()).isEqualTo("CARWOW_CALL");
    assertThat(e.phone()).isEqualTo("+447700900104");
    assertThat(e.vrm()).isNull();
    assertThat(e.firstName()).isNull();
  }

  @Test
  @DisplayName("Cazoo: first name from the subject, phone and email from tel:/mailto: links")
  void cazoo() throws Exception {
    ParsedEnquiry e = parsed("cazoo-enquiry.eml");
    assertThat(e.leadSourceCode()).isEqualTo("CAZOO");
    assertThat(e.firstName()).isEqualTo("Morgan");
    assertThat(e.phone()).isEqualTo("07700900105");
    assertThat(e.email()).isEqualTo("morgan.example@example.com");
    assertThat(e.vrm()).isEqualTo("FX67CZO");
    assertThat(e.businessRef()).isEqualTo("00000000000000000000000000000001");
  }

  @Test
  @DisplayName("eBay Motors Group: email only, registration from the subject")
  void ebay() throws Exception {
    ParsedEnquiry e = parsed("ebay-lead.eml");
    assertThat(e.leadSourceCode()).isEqualTo("EBAY");
    assertThat(e.firstName()).isEqualTo("Casey");
    assertThat(e.lastName()).isEqualTo("Example");
    assertThat(e.email()).isEqualTo("casey.example@example.com");
    assertThat(e.phone()).isNull();
    assertThat(e.vrm()).isEqualTo("FX16EBY");
  }

  @Test
  @DisplayName("ClickDealer ClickEngage, HTML only: read from the HTML part")
  void clickEngage() throws Exception {
    ParsedEnquiry e = parsed("clickdealer-engage.eml");
    assertThat(e.leadSourceCode()).isEqualTo("WEBSITE");
    assertThat(e.formatKey()).isEqualTo("CLICKDEALER_ENGAGE");
    assertThat(e.firstName()).isEqualTo("Sam");
    assertThat(e.lastName()).isEqualTo("Placeholder");
    assertThat(e.email()).isEqualTo("sam.placeholder@example.com");
    assertThat(e.phone()).isEqualTo("447700900106");
    assertThat(e.vrm()).isEqualTo("FX70CDE");
  }

  @Test
  @DisplayName("ClickDealer website form: key = value lines, registration from the form subject")
  void clickWebsite() throws Exception {
    ParsedEnquiry e = parsed("clickdealer-website.eml");
    assertThat(e.formatKey()).isEqualTo("CLICKDEALER_WEBSITE");
    assertThat(e.firstName()).isEqualTo("Taylor");
    assertThat(e.email()).isEqualTo("taylor.testcase@example.com");
    assertThat(e.phone()).isEqualTo("07700900107");
    assertThat(e.vrm()).isEqualTo("FX11CDW");
  }

  @Test
  @DisplayName("a forwarded copy is read from the original it quotes, when that sender is known")
  void forwardedFromAKnownSource() throws Exception {
    ParsedEnquiry e = parsed("forwarded-cargurus.eml");
    assertThat(e.parserSource()).isEqualTo("CARGURUS");
    assertThat(e.formatKey()).isEqualTo("CARGURUS_WEB");
    assertThat(e.firstName()).isEqualTo("Alex");
    assertThat(e.email()).isEqualTo("alex.fixture@example.com");
    assertThat(e.message()).doesNotContain("Sent:").contains("Name: Alex Fixture");
  }

  @Test
  @DisplayName("an unknown sender, a forward of one, and an unexpected layout all go to review")
  void reviewCases() throws Exception {
    assertThat(review("unknown-sender.eml").reason()).isEqualTo("UNKNOWN_SENDER");
    assertThat(review("forwarded-unknown.eml").reason()).isEqualTo("FORWARDED");
    LeadEmailParsers.Review layout = review("cargurus-unexpected-layout.eml");
    assertThat(layout.reason()).isEqualTo("FORMAT_MISMATCH");
    assertThat(layout.parserSource()).isEqualTo("CARGURUS");
  }

  @Test
  @DisplayName("CarGurus HTML lead (live 2026-12-16): each value on the line after its label")
  void cargurusHtml() throws Exception {
    ParsedEnquiry e = parsed("cargurus-web-html.eml");
    assertThat(e.leadSourceCode()).isEqualTo("CARGURUS");
    assertThat(e.firstName()).isEqualTo("Jamie");
    assertThat(e.lastName()).isEqualTo("Fixture");
    assertThat(e.email()).isEqualTo("jamie.fixture@example.com");
    assertThat(e.phone()).isEqualTo("07700900202");
    assertThat(e.vrm()).isEqualTo("FX22HTM");
  }

  @Test
  @DisplayName("Auto Trader lead with a message: first name and registration")
  void autotraderMessage() throws Exception {
    ParsedEnquiry e = parsed("autotrader-message-html.eml");
    assertThat(e.leadSourceCode()).isEqualTo("AUTOTRADER");
    assertThat(e.firstName()).isEqualTo("Morgan");
    assertThat(e.lastName()).isNull();
    assertThat(e.vrm()).isEqualTo("FX20ATM");
  }

  @Test
  @DisplayName("ClickDealer reservation (no format of its own): labelled fields, website source")
  void clickdealerReservation() throws Exception {
    ParsedEnquiry e = parsed("clickdealer-reservation.eml");
    assertThat(e.formatKey()).isEqualTo("CLICKDEALER_OTHER");
    assertThat(e.leadSourceCode()).isEqualTo("WEBSITE");
    assertThat(e.firstName()).isEqualTo("Robin");
    assertThat(e.lastName()).isEqualTo("Fixture");
    assertThat(e.email()).isEqualTo("robin.fixture@example.com");
    assertThat(e.phone()).isEqualTo("447700900303");
    assertThat(e.vrm()).isEqualTo("FX19CDR");
  }

  @Test
  @DisplayName(
      "ClickDealer credit check: labels without colons; the 0345 number is not the customer")
  void clickdealerCreditCheck() throws Exception {
    ParsedEnquiry e = parsed("clickdealer-credit-check.eml");
    assertThat(e.firstName()).isEqualTo("Casey");
    assertThat(e.lastName()).isEqualTo("Fixture");
    assertThat(e.email()).isEqualTo("casey.fixture@example.com");
    assertThat(e.phone()).isEqualTo("447700900404");
  }

  @Test
  @DisplayName("ClickDealer purchase enquiry: values between === markers")
  void clickdealerPurchase() throws Exception {
    ParsedEnquiry e = parsed("clickdealer-purchase.eml");
    assertThat(e.firstName()).isEqualTo("Drew");
    assertThat(e.email()).isEqualTo("drew.fixture@example.com");
    assertThat(e.phone()).isEqualTo("07700900606");
    assertThat(e.vrm()).isEqualTo("FX17PCE");
  }

  @Test
  @DisplayName("Cazoo part-exchange: name and registration from the subject, contact from the text")
  void cazooPartEx() throws Exception {
    ParsedEnquiry e = parsed("cazoo-part-ex.eml");
    assertThat(e.leadSourceCode()).isEqualTo("CAZOO");
    assertThat(e.formatKey()).isEqualTo("CAZOO_PART_EX");
    assertThat(e.firstName()).isEqualTo("Sam");
    assertThat(e.vrm()).isEqualTo("FX70CPX");
    assertThat(e.phone()).isEqualTo("07700900505");
    assertThat(e.email()).isEqualTo("sam.fixture@example.com");
  }

  @Test
  @DisplayName("HTML to text keeps mailto and tel targets and drops web links")
  void htmlToTextKeepsContactLinks() {
    assertThat(
            MimeReader.htmlToText(
                "<p>Call <a href=\"tel:07700900105\">Morgan</a> <a href=\"https://x\">site</a></p>"))
        .contains("Morgan <tel:07700900105>")
        .doesNotContain("https://x");
  }

  static MailMessage read(String name) throws IOException, MimeReader.UnreadableMessage {
    try (InputStream in = LeadEmailParsersTest.class.getResourceAsStream("/lead-emails/" + name)) {
      assertThat(in).as(name).isNotNull();
      return MimeReader.read(in.readAllBytes());
    }
  }

  private static ParsedEnquiry parsed(String name) throws Exception {
    LeadEmailParsers.Result result = LeadEmailParsers.parse(read(name));
    assertThat(result).as(name).isInstanceOf(LeadEmailParsers.Parsed.class);
    return ((LeadEmailParsers.Parsed) result).enquiry();
  }

  private static LeadEmailParsers.Review review(String name) throws Exception {
    LeadEmailParsers.Result result = LeadEmailParsers.parse(read(name));
    assertThat(result).as(name).isInstanceOf(LeadEmailParsers.Review.class);
    return (LeadEmailParsers.Review) result;
  }
}
