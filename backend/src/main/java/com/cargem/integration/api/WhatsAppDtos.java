package com.cargem.integration.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;

/**
 * The WhatsApp connection for administrators (EP-WA-001, ADR-160). Names, counts and times only:
 * never a secret, a token or anything a customer wrote.
 */
public final class WhatsAppDtos {

  private WhatsAppDtos() {}

  /**
   * @param available whether WhatsApp belongs to the caller's dealership; if not, nothing else is
   *     filled
   * @param configured every setting needed to receive is present
   * @param receiving the receiving switch is on
   * @param verifiedAt when Meta last checked the address
   * @param unknownNumber calls about a WhatsApp number Cargem is not set up for
   * @param refused calls without Meta's signature since the server started
   * @param sending staff can answer customers
   * @param testPhonesOnly this server writes only to a list of test phones
   * @param unhandled saved calls not handled yet
   * @param failed saved calls given up after repeated tries
   * @param filesWaiting customers' files not fetched yet; without an access token none can be
   * @param accessRefusedAt since when Meta refuses the access token
   */
  public record WhatsAppStatus(
      boolean available,
      boolean configured,
      boolean receiving,
      List<String> missingSettings,
      String phoneNumberId,
      String callbackPath,
      Instant verifiedAt,
      Instant lastReceivedAt,
      long received,
      long unknownNumber,
      long refused,
      Instant lastRefusedAt,
      boolean sending,
      List<String> missingForSending,
      boolean testPhonesOnly,
      long unhandled,
      long failed,
      long filesWaiting,
      Instant accessRefusedAt) {}

  /**
   * Cargem's number as Meta has it (EP-WA-013).
   *
   * @param problem why Meta could not be asked, in words; then nothing else is filled
   * @param phone the telephone number
   * @param name the name customers see
   * @param newName a name asked for at Meta that is not in use yet
   * @param newNameStatus how it stands: PENDING_REVIEW, APPROVED or DECLINED, among others
   * @param connected Cargem may send and receive with it
   * @param delivering Meta passes on to Cargem what customers write
   * @param onPhone the number is in WhatsApp Business on a phone as well (ADR-165): its name and
   *     picture are changed there, and it cannot be connected from here
   * @param phoneMessages Meta passes on what staff write on that phone as well; absent when the
   *     number is on no phone, or Meta did not say
   * @param quality what customers think of our messages: GREEN, YELLOW or RED
   * @param remarks what stands in the way or limits the number, in Meta's words
   */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record WhatsAppNumber(
      String problem,
      String phone,
      String name,
      String newName,
      String newNameStatus,
      boolean connected,
      boolean delivering,
      boolean onPhone,
      Boolean phoneMessages,
      String quality,
      List<String> remarks) {}

  /**
   * @param pin the six digits Meta asks for whenever the number is connected; never kept by Cargem
   * @param again connect it although it is connected: Meta wants that before it shows a new name
   */
  public record WhatsAppConnect(String pin, boolean again) {
    @Override
    public String toString() {
      return "WhatsAppConnect";
    }
  }
}
