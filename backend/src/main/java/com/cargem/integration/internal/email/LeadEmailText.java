package com.cargem.integration.internal.email;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Removes the text a lead source puts around every enquiry: its menu and buttons, adverts, legal
 * notices and copyright lines (INT-R-50, client 28 Dec). What is left is what staff read and what
 * the lead's message is made from. The stored original is never changed (INT-R-21).
 *
 * <p>Only known wording is removed, and only for the source that sends it; anything else is kept,
 * so a changed layout shows too much rather than losing what the customer wrote. Words are matched
 * across line breaks and extra spaces, because the same footer wraps differently in every email.
 *
 * <p>The text is untrusted (INT-R-37): repeats are possessive or bounded, so a hostile body cannot
 * make a pattern slow.
 */
final class LeadEmailText {

  /** Spaces, a "|" between footer links, and the link and image targets a plain-text part shows. */
  private static final String GAP =
      "(?:[\\s\\h]++|\\||<(?:https?|tel|mailto):[^>]*+>|\\[https?:[^\\]]*+\\])*+";

  /** The name of a picture, as a plain-text part shows it: "[Download on the App Store]". */
  private static final String PICTURE = "\\[[^\\]\\n]{0,80}+\\]";

  private static final String COPYRIGHT = "(?:\u00a9|&copy;|\\([cC]\\))";
  private static final String TO_END = "[\\s\\S]*+";

  /**
   * One picture or web link in Cazoo's footer. Its plain-text part shows a link as "( https://… )";
   * a copy passed on by Outlook shows "&lt;https://…>" and "[https://…]".
   */
  private static final String CAZOO_LINK =
      "(?:\\(\\s*+https?://[^()]{0,2000}+\\)|<https?://[^>]{0,2000}+>|\\[[^\\]]{0,2000}+\\])";

  private static final String CAZOO_LINKS = "(?:\\s*+" + CAZOO_LINK + "){0,40}+\\s*+";

  /** Footers by source: everything from the first match to the end of the email goes. */
  private static final Map<String, List<Pattern>> FOOTERS =
      Map.of(
          "CLICKDEALER",
          List.of(
              // The dealer's website and number are removed only as part of this block: a number on
              // its own above the notice may be the customer's.
              phrase(
                  "(?:Visit Configuration"
                      + GAP
                      + ")?(?:(?<!\\S)www\\.[^\\s<]++"
                      + GAP
                      + "(?:(?:\\+44|0) ?[38][0-9\\s\\h]{7,30}+"
                      + GAP
                      + ")?)?(?:This email was distributed by Click ?Dealer"
                      + TO_END
                      + "|Copyright "
                      + COPYRIGHT
                      + "[^\\n]{0,200}+\\s*+\\z)"),
              phrase(
                  "(?:Visit Configuration"
                      + GAP
                      + ")?(?<!\\S)www\\.[^\\s<]++"
                      + GAP
                      + "(?:\\+44|0) ?[38][0-9\\s\\h]{7,30}+"
                      + GAP
                      + "\\z")),
          "AUTOTRADER",
          List.of(
              // The app and social media pictures above these links go with them.
              phrase(
                  "(?:"
                      + PICTURE
                      + GAP
                      + "){0,20}+Privacy notice"
                      + GAP
                      + "Staying safe"
                      + GAP
                      + "(?:Manage email preferences|Auto ?[Tt]rader regards? this email)"
                      + TO_END),
              phrase(
                  "(?:Privacy notice"
                      + GAP
                      + ")?(?:Staying safe"
                      + GAP
                      + ")?Auto ?[Tt]rader regards? this email as a service email"
                      + TO_END),
              phrase(
                  "Please do not reply to this email, this is an automated response from an"
                      + " unmonitored mailbox"
                      + TO_END),
              phrase(COPYRIGHT + " ?[0-9]{4} Auto ?[Tt]rader Limited" + TO_END)),
          "CARGURUS",
          List.of(
              phrase(
                  "(?:CarGurus UK Limited, [0-9](?:(?!CarGurus UK)[\\s\\S]){0,300}?)?"
                      + "You received this email because you have a CarGurus"
                      + TO_END),
              phrase(COPYRIGHT + " ?[0-9]{4},? CarGurus, Inc" + TO_END)),
          "AACARS",
          List.of(
              phrase("View on AA Cars\\h*+(?:>|\\r?\\n|\\z)" + TO_END),
              phrase("(?:=++ )?Sell more cars with free breakdown cover" + TO_END),
              phrase("The senders of this email are The Used Car Sites Limited" + TO_END)),
          "CAZOO",
          List.of(
              // The advert button, review and social media links go only as part of this block: a
              // link anywhere else may be the customer's.
              phrase(
                  "(?:View vehicle advert|\\[cazoo logo\\]|\\[Trustpilot[^\\]]{0,40}+\\]"
                      + "|\\(\\s*+https?://[^()\\s]{0,40}?trustpilot\\.com/review/cazoo[^()]{0,2000}+\\)"
                      + "|Follow us)"
                      + CAZOO_LINKS
                      + "(?:Follow us"
                      + CAZOO_LINKS
                      + ")?This email was sent by Motors\\.co\\.uk Limited"
                      + TO_END),
              phrase("This email was sent by Motors\\.co\\.uk Limited" + TO_END),
              phrase("Motors\\.co\\.uk Limited is a limited company registered in" + TO_END),
              phrase(
                  "Original Recipients:[^\\n]{0,500}+\\s++CorrelationID: ?[0-9A-Fa-f-]{8,64}+\\s*+\\z")));

  /**
   * What Autotrader puts above the enquiry: an invisible preview filler, its menu, the heading and
   * the portal button. Taken off the top one piece at a time, stopping at the first other word.
   */
  private static final Pattern AUTOTRADER_TOP =
      phrase(
          "(?:[\\s\\h\\p{Cf}\u034f]++|&(?:#8204|#x200[cC]|zwnj|nbsp|#160|#847|shy);|\\|"
              + "|<https?://[^>]*+>|\\[https?://[^\\]]*+\\]|"
              + PICTURE
              + "|(?:Blog|Webinars|Solutions|Lead update|View online lead in portal"
              + "|You have a new (?:online )?lead via Auto ?[Tt]rader)(?![\\p{L}\\p{N}]))");

  private LeadEmailText() {}

  /** {@code text} without the source's own wording; unchanged for any other source. */
  static String withoutBoilerplate(String source, String text) {
    if (source == null || text == null) {
      return text;
    }
    int end = text.length();
    for (Pattern footer : FOOTERS.getOrDefault(source, List.of())) {
      Matcher m = footer.matcher(text);
      if (m.find()) {
        end = Math.min(end, m.start());
      }
    }
    int start = 0;
    if ("AUTOTRADER".equals(source)) {
      Matcher m = AUTOTRADER_TOP.matcher(text);
      while (start < end && m.region(start, end).lookingAt()) {
        start = m.end();
      }
    }
    String kept = text.substring(start, Math.max(start, end));
    // An email that is nothing but boilerplate is shown whole rather than as an empty message.
    return kept.isBlank() ? text : kept;
  }

  /** A space in {@code regex} stands for any run of white space, and " ?" for any or none. */
  private static Pattern phrase(String regex) {
    return Pattern.compile(regex.replace(" ?", "\\s*+").replace(" ", "\\s++"));
  }
}
