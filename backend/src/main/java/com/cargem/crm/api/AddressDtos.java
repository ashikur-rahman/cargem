package com.cargem.crm.api;

/** Postcode address lookup (ADR-114, EP-ADDR-001). */
public final class AddressDtos {

  private AddressDtos() {}

  /** One address at the postcode, shaped for a customer record. {@code label} is one line. */
  public record Address(
      String label,
      String addressLine1,
      String addressLine2,
      String town,
      String county,
      String postcode) {}
}
