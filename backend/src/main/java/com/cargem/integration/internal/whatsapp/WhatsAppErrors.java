package com.cargem.integration.internal.whatsapp;

import java.util.Set;

/**
 * Meta's error codes in words a salesperson can act on (ADR-161), after Meta's list as read on 31
 * December 2026. Never Meta's own text.
 */
final class WhatsAppErrors {

  /** "Too fast": Meta did not take the message, so it may be sent again after a pause. */
  static final Set<Integer> SLOW_DOWN = Set.of(4, 80007, 130429, 131056);

  private WhatsAppErrors() {}

  /** Meta refused the access token, or what it may do; an administrator must see to it. */
  static boolean isAboutAccess(int code) {
    return code == 0
        || code == 3
        || code == 10
        || code == 190
        || code == 131005
        || (code >= 200 && code < 300);
  }

  static String explain(int code) {
    if (isAboutAccess(code)) {
      return "Meta refused Cargem's access. Tell an administrator.";
    }
    return switch (code) {
      case 131047 ->
          "More than 24 hours since the customer's last message. Send a template instead.";
      case 131026 ->
          "WhatsApp could not deliver it. The number may not be on WhatsApp. Try a call or an email.";
      case 130403 ->
          "This customer has blocked Cargem's number on WhatsApp. Try a call or an email.";
      case 130497 -> "WhatsApp does not let businesses write to this country.";
      case 131030 -> "This phone is not on Meta's list of test phones.";
      case 131021 -> "This is Cargem's own number.";
      case 130472, 131049 ->
          "WhatsApp held it back to spare this customer business messages. Try a call or an email.";
      case 131050 -> "The customer has stopped marketing messages from businesses.";
      case 131042 -> "Meta has a problem with the payment method. Tell an administrator.";
      case 131031, 368 -> "Meta has restricted this WhatsApp account. Tell an administrator.";
      case 33, 131037, 131045, 133010, 133015 ->
          "This WhatsApp number is not ready at Meta. Tell an administrator.";
      case 131048, 131064 ->
          "Meta has limited how much Cargem may send for now. Tell an administrator.";
      case 4, 80007, 130429, 131056 -> "WhatsApp asked us to slow down. Try again in a minute.";
      case 132000, 132005, 132012, 132018 ->
          "The template's details do not fit. Check what you filled in.";
      case 131063, 132001, 132007, 132015, 132016 ->
          "This template can no longer be used. Choose another.";
      case 131000, 131016, 131057, 133004, 1, 2 ->
          "WhatsApp has a fault at the moment. Try again later.";
      default -> "WhatsApp did not accept the message (Meta's error " + code + ").";
    };
  }

  /**
   * Whether the same question may get another answer: a fault, too fast, or no answer of Meta's.
   */
  static boolean mayBlockLater(int code) {
    return isAboutAccess(code)
        || SLOW_DOWN.contains(code)
        || Set.of(-1, 1, 2, 131000, 131016, 139102, 139103).contains(code);
  }

  /** Why Meta did not block or unblock somebody. */
  static String aboutBlocking(int code) {
    if (isAboutAccess(code)) {
      return explain(code);
    }
    if (mayBlockLater(code)) {
      return "WhatsApp has a fault at the moment.";
    }
    return switch (code) {
        // Meta gives this one also for a number that is not on WhatsApp.
      case 131047 -> "WhatsApp blocks only somebody who wrote in the last 24 hours.";
      case 139101 -> "WhatsApp's list of blocked people is full.";
      default -> "WhatsApp did not accept it (Meta's error " + code + ").";
    };
  }

  /** Why Meta would not show or connect the number, for an administrator. */
  static String aboutTheNumber(int code) {
    if (isAboutAccess(code)) {
      return "Meta refuses the access token. Make a new one, or give its system user the app and the"
          + " WhatsApp account, then change WHATSAPP_ACCESS_TOKEN on the server.";
    }
    return switch (code) {
      case 33, 100 ->
          "Meta does not know this number or account. Check WHATSAPP_PHONE_NUMBER_ID and"
              + " WHATSAPP_BUSINESS_ACCOUNT_ID on the server, and that the system user may use them.";
      case 133005 ->
          "This number already has a PIN at Meta, and it is another one. Type that PIN, or switch"
              + " two-step verification off for the number in WhatsApp Manager.";
      case 133006 -> "Meta has not checked this number yet. Confirm it there first with the code.";
      case 133008, 133009 -> "Too many wrong PINs. Meta asks you to wait before the next try.";
      case 133015 ->
          "The number's old WhatsApp account is still being removed. Try again in five minutes.";
      case 133016 -> "Meta allows ten tries in three days, and they are used up. Wait three days.";
      default -> "Meta did not accept it (error " + code + "). Try again later.";
    };
  }
}
