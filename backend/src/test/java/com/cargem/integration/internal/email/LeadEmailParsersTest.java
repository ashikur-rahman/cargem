package com.cargem.integration.internal.email;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.integration.internal.email.LeadEmailParsers.ParsedEnquiry;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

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
  @DisplayName("AA Cars lead (client sample 21 Dec): customer, postcode, offer and the advert")
  void aaCars() throws Exception {
    ParsedEnquiry e = parsed("aacars-lead.eml");
    assertAaCars(e);
  }

  @Test
  @DisplayName("AA Cars lead forwarded twice through the sales mailbox is read from the original")
  void aaCarsForwarded() throws Exception {
    ParsedEnquiry e = parsed("aacars-forwarded.eml");
    assertAaCars(e);
    assertThat(e.message()).doesNotContain("Sent:").doesNotContain("breakdown");
  }

  @Test
  @DisplayName("AA Cars: a long advert title wrapped over two lines is joined (live 21 Dec)")
  void aaCarsWrappedTitle() {
    String text =
        String.join(
            "\n",
            "First name: Sam",
            "Last name: Fixture",
            "Phone number: 07700900707",
            "Email: sam.fixture@example.com",
            "Postcode: zz99zz",
            "Message:",
            " Is this car available? <https://example.invalid/a>",
            "==  MG MG",
            "HS 1.5 T-GDI 16.6kWh Exclusive Auto Euro 6 (s/s) 5dr  ==",
            " *\u00a311,544* ",
            " 2022 ",
            " 64,012 miles ",
            " Petrol Plug-in Hybri ",
            " Automatic ",
            "Reg: FX22AAC");
    LeadEmailParsers.Result result =
        LeadEmailParsers.parse(
            new MailMessage(
                "<fx-aacars-3@fixtures.example>",
                "noreply@theaacars.com",
                "Hiltop Motors, you've got a new lead",
                null,
                text));
    ParsedEnquiry e = ((LeadEmailParsers.Parsed) result).enquiry();
    assertThat(e.postcode()).isEqualTo("ZZ9 9ZZ");
    assertThat(e.message())
        .startsWith("Is this car available?\n\n")
        .contains("Vehicle: MG MG HS 1.5 T-GDI 16.6kWh Exclusive Auto Euro 6 (s/s) 5dr\n")
        .contains("Price: £11,544")
        .contains("Fuel: Petrol Plug-in Hybri")
        .contains("Postcode: ZZ9 9ZZ")
        .doesNotContain("==");
  }

  private static void assertAaCars(ParsedEnquiry e) {
    assertThat(e.parserSource()).isEqualTo("AACARS");
    assertThat(e.leadSourceCode()).isEqualTo("AACARS");
    assertThat(e.formatKey()).isEqualTo("AACARS_LEAD");
    assertThat(e.firstName()).isEqualTo("Robin");
    assertThat(e.lastName()).isEqualTo("Fixture");
    assertThat(e.phone()).isEqualTo("07700900606");
    assertThat(e.email()).isEqualTo("robin.fixture@example.com");
    assertThat(e.postcode()).isEqualTo("AB1 2CD");
    assertThat(e.vrm()).isEqualTo("FX69AAC");
    assertThat(e.message())
        .startsWith("I offer 12500 for this car.")
        .contains("Vehicle: Mazda CX-5 2.2 SKYACTIV-D GT Sport Nav+ Auto 4WD Euro 6 (s/s) 5dr")
        .contains("Price: £13,267")
        .contains("Year: 2019")
        .contains("Mileage: 50,374 miles")
        .contains("Fuel: Diesel")
        .contains("Gearbox: Automatic")
        .contains("Reg: FX69AAC")
        .contains("Postcode: AB1 2CD")
        .doesNotContain("Image of")
        .doesNotContain("Customer Services Manager");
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

  /** ADR-142: every labelled sender, with the name left blank and the next field on its line. */
  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "dealer-leads@messages.cargurus.com|Lead submission from CarGurus|:",
        "noreply@clickdealer.co.uk|A customer made an enquiry|:",
        "enquiries@clickdealer.co.uk|New Enquiry|="
      })
  @DisplayName("a blank name before another field on the same line is no name, never \"Email:\"")
  void blankNameIsNotTheNextLabel(String sender, String subject, String sep) {
    for (String body :
        java.util.List.of(
            "Name: Email: sam.fixture@example.com Telephone: 07700900711",
            "Name: Email: sam.fixture@example.com\nTelephone: 07700900711",
            "Name:\nEmail: sam.fixture@example.com\nTelephone: 07700900711")) {
      ParsedEnquiry e = read(sender, subject, body.replace(":", sep));
      assertThat(e.firstName()).as(body).isNull();
      assertThat(e.lastName()).as(body).isNull();
      assertThat(e.email()).as(body).isEqualTo("sam.fixture@example.com");
      assertThat(e.phone()).as(body).isEqualTo("07700900711");
    }
    ParsedEnquiry named =
        read(sender, subject, "Name: Sam Fixture Email: sam.fixture@example.com".replace(":", sep));
    assertThat(named.firstName()).isEqualTo("Sam");
    assertThat(named.lastName()).isEqualTo("Fixture");
  }

  private static ParsedEnquiry read(String sender, String subject, String body) {
    var result =
        LeadEmailParsers.parse(
            new MailMessage("<fx-blank@fixtures.example>", sender, subject, null, body));
    assertThat(result).isInstanceOf(LeadEmailParsers.Parsed.class);
    return ((LeadEmailParsers.Parsed) result).enquiry();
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
  @DisplayName("ClickDealer reservation: labelled fields, website source (ADR-136)")
  void clickdealerReservation() throws Exception {
    ParsedEnquiry e = parsed("clickdealer-reservation.eml");
    assertThat(e.formatKey()).isEqualTo("CLICKDEALER_RESERVATION");
    assertThat(e.leadSourceCode()).isEqualTo("WEBSITE");
    assertThat(e.firstName()).isEqualTo("Robin");
    assertThat(e.lastName()).isEqualTo("Fixture");
    assertThat(e.email()).isEqualTo("robin.fixture@example.com");
    assertThat(e.phone()).isEqualTo("447700900303");
    assertThat(e.vrm()).isEqualTo("FX19CDR");
  }

  @Test
  @DisplayName("ClickDealer reservation: the amount paid and the date, London time (ADR-136)")
  void clickdealerReservationAmountAndDate() throws Exception {
    LeadEmailParsers.Reservation r =
        LeadEmailParsers.reservation(read("clickdealer-reservation.eml"));
    assertThat(r).isNotNull();
    assertThat(r.amount()).isEqualByComparingTo(new BigDecimal("99.00"));
    assertThat(r.amount().scale()).isEqualTo(2);
    // "14/12/2026 17:22 pm": a 24-hour time with a stray suffix; December is GMT.
    assertThat(r.reservedAt()).isEqualTo(Instant.parse("2026-12-14T17:22:00Z"));
  }

  @Test
  @DisplayName("Only a reservation format reports a reservation; an enquiry email does not")
  void onlyReservationEmailsReserve() throws Exception {
    assertThat(LeadEmailParsers.reservation(read("clickdealer-engage.eml"))).isNull();
    assertThat(LeadEmailParsers.reservation(read("clickdealer-credit-check.eml"))).isNull();
  }

  @Test
  @DisplayName("Reservation dates: 12-hour and 24-hour times, British summer time, nonsense")
  void reservationDates() {
    assertThat(LeadEmailParsers.londonInstant("14/12/2026 5:22 pm"))
        .isEqualTo(Instant.parse("2026-12-14T17:22:00Z"));
    assertThat(LeadEmailParsers.londonInstant("01/07/2026 09:05"))
        .isEqualTo(Instant.parse("2026-07-01T08:05:00Z"));
    assertThat(LeadEmailParsers.londonInstant("14/12/2026 12:10 am"))
        .isEqualTo(Instant.parse("2026-12-14T00:10:00Z"));
    assertThat(LeadEmailParsers.londonInstant("14/12/2026"))
        .isEqualTo(Instant.parse("2026-12-14T00:00:00Z"));
    assertThat(LeadEmailParsers.londonInstant("31/02/2026 10:00")).isNull();
    assertThat(LeadEmailParsers.londonInstant("tomorrow")).isNull();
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
