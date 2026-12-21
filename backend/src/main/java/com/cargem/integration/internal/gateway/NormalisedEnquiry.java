package com.cargem.integration.internal.gateway;

/**
 * What one provider record says, in the gateway's terms (ADR-132). Any field may be null. {@code
 * siteCode} names the site the provider account is mapped to; null means the default site.
 */
public record NormalisedEnquiry(
    String firstName,
    String lastName,
    String email,
    String phone,
    String vehicleRegistration,
    String postcode,
    String sourceCode,
    String subject,
    String message,
    String siteCode) {

  /** At least one field CRM can identify a customer or vehicle by. */
  public boolean identifiable() {
    return notBlank(email)
        || notBlank(phone)
        || notBlank(firstName)
        || notBlank(vehicleRegistration);
  }

  private static boolean notBlank(String value) {
    return value != null && !value.isBlank();
  }
}
