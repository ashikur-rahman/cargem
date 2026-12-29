package com.cargem.integration.internal.email;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * What each lead source puts around an enquiry is removed and the enquiry is kept whole (INT-R-50).
 * The notices are the client's samples of 28 and 29 Dec; every person here is invented.
 */
class LeadEmailTextTest {

  private static final String CLICKDEALER_FOOTER =
      """
       Visit Configuration <https://tracking.example/v>

                     www.cargem.co.uk <http://www.cargem.co.uk>

                      0345 257 9000 <tel:0345 257 9000>

                This email was distributed by Click Dealer Ltd, Winton House,
      Stoke Road, Stoke-on-Trent ST4 2RW on behalf of Hiltop Motors Ltd T/A
      CARGEM. Click Dealer Ltd accepts no liability for the content of this
      email, or for the consequences of any actions taken.
         Copyright \u00a9 Hiltop Motors Ltd T/A CARGEM
      """;

  private static final String AUTOTRADER_TOP =
      """
      You have a new lead via Autotrader
       &#8204; &#8204; &#8204; &#8204; &#8204; &#8204; &#8204;
       \u200c \u200c \u00a0\u200c \u034f \u200c
       Blog
       Webinars
       Solutions
       Lead update
       You have a new lead via Autotrader
       View online lead in portal <https://portal.example/lead>
       View online lead in portal
       Lead update
       You have a new lead via Autotrader
       View online lead in portal
       View online lead in portal
      """;

  private static final String AUTOTRADER_FOOTER =
      """
      Privacy notice <https://www.example/privacy>
       |
       Staying safe
       Autotrader regard this email as a service email.
       Please do not reply to this email, this is an automated response from an unmonitored
       mailbox. If you need help, get in touch via our contact us page .
       \u00a9 2027 Autotrader Limited. No.3 Circle Square, 3 Hawkshaw Street M1 7BL. Registered in
       England and Wales with Company number: 03909628.
      """;

  private static final String CARGURUS_FOOTER =
      """
       CarGurus UK Limited, 1 Ashley Road, 3rd Floor, Altrincham, Cheshire WA14 2DT
       You received this email because you have a CarGurus package
       \u00a9 2026, CarGurus, Inc., all rights reserved.
       Contact
       |
       Privacy Notice
      """;

  private static final String AACARS_FOOTER =
      """
      View on AA Cars     >

                                  == Sell more cars with free breakdown cover ==

        Don't forget, you can offer all your customers free Basic Breakdown
      Cover\u2021 for up to a year. Give us a call on 01920 877 750.

               Call us     > <tel:+441920877750>

                            All the best,

       Customer Services Manager

        The senders of this email are The Used Car Sites Limited T/A AA CARS &
      VCARS.

        \u00a9 Automobile Association Developments Ltd 2025
      """;

  private static final String CAZOO_FOOTER =
      """
      View vehicle advert ( https://www.cazoo.co.uk/cars-for-sale/1/?utm_source=transactional&utm_campaign=dpv?utm_source=brevo )

      ( https://www.trustpilot.com/review/cazoo.co.uk?utm_source=brevo ) ( https://www.trustpilot.com/review/cazoo.co.uk?utm_source=brevo )

      Follow us

      ( https://www.facebook.com/cazoo/?utm_source=brevo )

      ( https://twitter.com/cazoo?utm_source=brevo )

      ( https://www.instagram.com/cazoo/?utm_source=brevo )

      ( https://uk.linkedin.com/company/cazoo?utm_source=brevo )

      This email was sent by Motors.co.uk Limited, which trades as Cazoo. We use third party service providers to support delivery and operation of our services. For more information about how we use your data, please see our Privacy Notice ( https://dealer.cazoo.co.uk/privacy-notice/?utm_source=brevo )
      Motors.co.uk Limited is a limited company registered in England and Wales with company number 05975777 and registered office at 27 Old Gloucester Street, London, United Kingdom, WC1N 3AX.

      Original Recipients: sales@dealer.example

      CorrelationID: 00000000000000000000000000000001
      """;

  private static final String CAZOO_LEAD =
      """
      New sales lead
      BMW 5 Series
      FX67CZO Listed at \u00a311,408
      Call Morgan ( tel:07700900105 )
      Email Morgan ( morgan.example@example.com )
      Customer message
      Follow us up please. This is my car: ( https://www.example.com/my-car )
      """;

  private static final String CLICKDEALER_LEAD =
      """
      A customer made an enquiry!
      Vehicle
      Title: 2020 VOLKSWAGEN POLO 1.0 TSI Match 5dr
      Registration: FX70CDE
      Customer
      Name: Sam Placeholder
      Email: sam.placeholder@example.com
      Message: Can I see it on Saturday?
      Telephone: 07700900106
      """;

  private static final String AUTOTRADER_LEAD =
      """
      Hi Dealer,
      Riley T****r has submitted an online lead for your Volvo XC60, registration FX21ATR.
      Message
      Is there a privacy notice for the finance form? Staying safe is important to me.
      """;

  private static final String CARGURUS_LEAD =
      """
      Name: Alex Fixture
      Email: alex.fixture@example.com
      Phone number: 07700 900101
      Customer comments: I saw this on CarGurus UK Limited, is it still available?
      Seller details
      Name: Example Motors Ltd
      """;

  private static final String AACARS_LEAD =
      """
      First name: Robin
      Phone number: 07700900606
      Message:
      I want to view on AA Cars the full history, can you add photos?
      Reg: FX69AAC
      """;

  @Test
  @DisplayName("Click Dealer: the website block, legal notice and copyright go; the lead stays")
  void clickDealer() {
    assertCleaned("CLICKDEALER", CLICKDEALER_LEAD, CLICKDEALER_LEAD + CLICKDEALER_FOOTER);
  }

  @Test
  @DisplayName("Click Dealer: a footer without the website block leaves the customer's number")
  void clickDealerKeepsTheCustomersNumber() {
    String lead = CLICKDEALER_LEAD.replace("Telephone: 07700900106", "Telephone:\n0800 900 1066");
    assertCleaned(
        "CLICKDEALER", lead, lead + "This email was distributed by Click Dealer Ltd, Winton House");
    assertCleaned("CLICKDEALER", lead, lead + "Copyright \u00a9 Example Motors\n");
  }

  @Test
  @DisplayName("Autotrader: menu, preview filler and portal buttons above, notices below")
  void autotrader() {
    assertCleaned(
        "AUTOTRADER", AUTOTRADER_LEAD, AUTOTRADER_TOP + AUTOTRADER_LEAD + AUTOTRADER_FOOTER);
  }

  @Test
  @DisplayName("Autotrader's other layout: picture names around the lead, a shorter last line")
  void autotraderWithPictures() {
    String top =
        """
        [Part exchange vehicle main image] <https://portal.example/a>
        [https://images.example/logo.png]
        Lead update
        You have a new lead via Autotrader
        View online lead in portal<https://portal.example/lead>
        """;
    String bottom =
        """
        [Autotrader] <https://www.example/>
        [TikTok]         [Facebook] <https://www.example/f>    [Instagram]
        [Get it on Google Play]            [Download on the App Store] <https://www.example/s>
        Privacy notice<https://www.example/p> | Staying safe<https://www.example/q> | Manage email
        preferences<https://www.example/r>
        """;
    assertCleaned("AUTOTRADER", AUTOTRADER_LEAD, top + AUTOTRADER_LEAD + bottom);
  }

  @Test
  @DisplayName("Click Dealer: the dealer's logo inside the website block goes with it")
  void clickDealerWithALogo() {
    String footer =
        CLICKDEALER_FOOTER.replace(
            "www.cargem.co.uk <", "[https://images.example/logos/1.png]\nwww.cargem.co.uk <");
    assertThat(footer).contains("logos/1.png");
    assertCleaned("CLICKDEALER", CLICKDEALER_LEAD, CLICKDEALER_LEAD + footer);
  }

  @Test
  @DisplayName("CarGurus: the address, package notice and copyright")
  void carGurus() {
    assertCleaned("CARGURUS", CARGURUS_LEAD, CARGURUS_LEAD + CARGURUS_FOOTER);
  }

  @Test
  @DisplayName("AA Cars: the adverts and notices after the vehicle")
  void aaCars() {
    assertCleaned("AACARS", AACARS_LEAD, AACARS_LEAD + AACARS_FOOTER);
  }

  @Test
  @DisplayName("Cazoo: the advert button, review and social links, notices and reference")
  void cazoo() {
    assertCleaned("CAZOO", CAZOO_LEAD, CAZOO_LEAD + CAZOO_FOOTER);
    // Without the advert button the customer's own link, just above, still stays.
    String noButton = CAZOO_FOOTER.substring(CAZOO_FOOTER.indexOf("( https://www.trustpilot"));
    assertCleaned("CAZOO", CAZOO_LEAD, CAZOO_LEAD + noButton);
    // The notices alone, and the reference alone.
    assertCleaned(
        "CAZOO", CAZOO_LEAD, CAZOO_LEAD + noButton.substring(noButton.indexOf("This email was")));
    assertCleaned(
        "CAZOO", CAZOO_LEAD, CAZOO_LEAD + noButton.substring(noButton.indexOf("Original Rec")));
  }

  @Test
  @DisplayName("Cazoo as Outlook passes it on: picture names and links in angle brackets")
  void cazooWithPictures() {
    String bottom =
        """
        [cazoo logo]

        [Trustpilot Stars] <https://links.example/a> [Trustpilot Logo]  <https://links.example/b>

        Follow us
        [https://images.example/1.png?e=x] <https://links.example/c>
        [https://images.example/2.png?e=y] <https://links.example/d>
        This email was sent by Motors.co.uk Limited, which trades as Cazoo. Privacy Notice<https://links.example/e>
        Motors.co.uk Limited is a limited company registered in England and Wales
        Original Recipients: sales@dealer.example
        CorrelationID: 00000000000000000000000000000001
        """;
    String lead = "[cazoo logo]\n" + CAZOO_LEAD;
    assertCleaned("CAZOO", lead, lead + bottom);
  }

  @Test
  @DisplayName("Cazoo: the reference is still read for the lead, though staff no longer see it")
  void cazooKeepsItsReference() {
    MailMessage mail =
        new MailMessage(
            "<fx-clean-4@fixtures.example>",
            "dealerleads@info.cazoo.co.uk",
            "Enquiry - BMW 5 Series FX67CZO - Morgan",
            null,
            CAZOO_LEAD + CAZOO_FOOTER);
    LeadEmailParsers.Parsed lead = (LeadEmailParsers.Parsed) LeadEmailParsers.parse(mail);
    assertThat(lead.enquiry().businessRef()).isEqualTo("00000000000000000000000000000001");
    assertThat(lead.enquiry().phone()).isEqualTo("07700900105");
    assertThat(lead.enquiry().message()).isEqualTo(CAZOO_LEAD.trim());
  }

  @Test
  @DisplayName("The same footer on one line, or wrapped at every word, is removed too")
  void anyWrapping() {
    for (String gap : new String[] {" ", "\n", "\r\n   "}) {
      assertCleaned(
          "CLICKDEALER", CLICKDEALER_LEAD, CLICKDEALER_LEAD + rewrap(CLICKDEALER_FOOTER, gap));
      assertCleaned(
          "AUTOTRADER",
          AUTOTRADER_LEAD,
          rewrap(AUTOTRADER_TOP, gap) + gap + AUTOTRADER_LEAD + rewrap(AUTOTRADER_FOOTER, gap));
      assertCleaned("CARGURUS", CARGURUS_LEAD, CARGURUS_LEAD + rewrap(CARGURUS_FOOTER, gap));
      assertCleaned("AACARS", AACARS_LEAD, AACARS_LEAD + rewrap(AACARS_FOOTER, gap));
      assertCleaned("CAZOO", CAZOO_LEAD, CAZOO_LEAD + rewrap(CAZOO_FOOTER, gap));
    }
  }

  @Test
  @DisplayName("A source's wording is removed only from that source's emails")
  void onlyItsOwnSource() {
    String text = AUTOTRADER_LEAD + CARGURUS_FOOTER;
    assertThat(LeadEmailText.withoutBoilerplate("AUTOTRADER", text)).isEqualTo(text);
    assertThat(LeadEmailText.withoutBoilerplate("CARWOW", text)).isEqualTo(text);
    assertThat(LeadEmailText.withoutBoilerplate(null, text)).isEqualTo(text);
  }

  @Test
  @DisplayName("An email with nothing but boilerplate is shown whole, not empty")
  void nothingElse() {
    assertThat(LeadEmailText.withoutBoilerplate("CARGURUS", CARGURUS_FOOTER))
        .isEqualTo(CARGURUS_FOOTER);
  }

  @Test
  @DisplayName("The lead's message and the review screen both use the cleaned text")
  void messageAndReviewScreen() {
    MailMessage mail =
        new MailMessage(
            "<fx-clean-1@fixtures.example>",
            "noreply@clickdealer.co.uk",
            "A customer made an enquiry!",
            null,
            CLICKDEALER_LEAD + CLICKDEALER_FOOTER);
    LeadEmailParsers.Parsed lead = (LeadEmailParsers.Parsed) LeadEmailParsers.parse(mail);
    assertThat(lead.enquiry().phone()).isEqualTo("07700900106");
    assertThat(lead.enquiry().message()).isEqualTo(CLICKDEALER_LEAD.trim());
    assertThat(LeadEmailParsers.readableText(mail)).isEqualTo(CLICKDEALER_LEAD.trim());
  }

  @Test
  @DisplayName("A forwarded copy keeps the note above it and loses the source's boilerplate")
  void forwarded() {
    String above =
        """
        Please ring today.
        From: Autotrader <no-reply@autotrader.co.uk>
        Sent: 28 December 2026 09:00
        Subject: You have a new online lead via Autotrader
        """;
    MailMessage mail =
        new MailMessage(
            "<fx-clean-2@fixtures.example>",
            "staff@dealer.example",
            "FW: You have a new online lead via Autotrader",
            null,
            above + AUTOTRADER_TOP + AUTOTRADER_LEAD + AUTOTRADER_FOOTER);
    assertThat(LeadEmailParsers.readableText(mail)).isEqualTo(above + AUTOTRADER_LEAD.trim());
  }

  @Test
  @DisplayName("AA Cars without an advert: the message does not run on into the footer")
  void aaCarsWithoutAnAdvert() {
    MailMessage mail =
        new MailMessage(
            "<fx-clean-3@fixtures.example>",
            "noreply@theaacars.com",
            "Hiltop Motors, you've got a new lead",
            null,
            "First name: Robin\nPhone number: 07700900606\nMessage:\nPlease call me\n"
                + AACARS_FOOTER);
    LeadEmailParsers.Parsed lead = (LeadEmailParsers.Parsed) LeadEmailParsers.parse(mail);
    assertThat(lead.enquiry().message()).isEqualTo("Please call me");
  }

  @Test
  @DisplayName("A hostile body of repeated markers is handled quickly")
  void hostileBody() {
    String[] pieces = {
      " ",
      "\u200c ",
      "www.",
      "www.a ",
      "Copyright \u00a9 ",
      "Visit Configuration ",
      "| ",
      "View on AA Cars",
      "CarGurus UK Limited, ",
      "Privacy notice ",
      "0345 257 9000 ",
      "<https://",
      "= ",
      "&#8204;",
      "Blog ",
      "[a] ",
      "[",
      "[https://",
      "( https://",
      "( https://a ) ",
      "( https://trustpilot.com/review/cazoo ) ",
      "View vehicle advert ",
      "Follow us ",
      "[cazoo logo] ",
      "Original Recipients: "
    };
    Assertions.assertTimeoutPreemptively(
        Duration.ofSeconds(20),
        () -> {
          for (String piece : pieces) {
            String body = piece.repeat(200_000 / piece.length()) + "x";
            for (String source :
                new String[] {"CLICKDEALER", "AUTOTRADER", "CARGURUS", "AACARS", "CAZOO"}) {
              LeadEmailText.withoutBoilerplate(source, body);
            }
          }
        });
  }

  private static void assertCleaned(String source, String lead, String email) {
    assertThat(LeadEmailText.withoutBoilerplate(source, email).trim())
        .as(source)
        .isEqualTo(lead.trim());
  }

  private static String rewrap(String text, String gap) {
    return String.join(gap, text.trim().split("[ \\n]+"));
  }
}
