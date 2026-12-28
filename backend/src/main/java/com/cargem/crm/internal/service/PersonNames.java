package com.cargem.crm.internal.service;

import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.util.regex.Pattern;

/**
 * What can be a person's name (ADR-142). An enquiry email whose name was blank once gave a customer
 * the next field's label, "Email:", as a name; a label, an address or a link never is one.
 */
final class PersonNames {

  /** A colon, an equals sign, an at sign or a link, or nothing but a form's own label. */
  private static final Pattern NOT_A_NAME =
      Pattern.compile(
          "(?i).*[:=@].*|.*https?.*|(?:e-?mail(?: address)?|(?:tele)?phone(?: number)?"
              + "|mobile(?: number)?|(?:first|last|full|your|customer) name|surname|forename"
              + "|name|registration|postcode)");

  private PersonNames() {}

  static boolean isName(String value) {
    return !NOT_A_NAME.matcher(value.trim()).matches();
  }

  /** The name, trimmed; null when blank or not a name, for an enquiry that must still be kept. */
  static String orNull(String value) {
    return value == null || value.isBlank() || !isName(value) ? null : value.trim();
  }

  /** Refuses a name a person typed that is not one. */
  static void require(String... names) {
    for (String name : names) {
      if (name != null && !name.isBlank() && !isName(name)) {
        throw new DomainException(
            ErrorCode.VALIDATION_FAILED, "\"" + name.trim() + "\" is not a person's name");
      }
    }
  }
}
