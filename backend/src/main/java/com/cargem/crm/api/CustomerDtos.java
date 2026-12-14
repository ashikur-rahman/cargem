package com.cargem.crm.api;

import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/** Customer profile contract. Field names are the wire format. */
public final class CustomerDtos {

  private CustomerDtos() {}

  public record CreateCustomerRequest(
      @Size(max = 12) String customerType,
      @Size(max = 20) String title,
      @Size(max = 80) String firstName,
      @Size(max = 80) String middleName,
      @Size(max = 80) String lastName,
      LocalDate dateOfBirth,
      @Size(max = 120) String placeOfBirth,
      @Size(max = 30) String gender,
      @Size(max = 40) String drivingLicenceNumber,
      LocalDate licenceStartDate,
      LocalDate licenceExpiryDate,
      @Size(max = 20) String licenceIssueNumber,
      @Size(max = 160) String companyName,
      @Size(max = 40) String companyRegistrationNumber,
      @Size(max = 20) String vatNumber,
      @Size(max = 160) String addressLine1,
      @Size(max = 160) String addressLine2,
      @Size(max = 16) String postcode,
      @Size(max = 80) String county,
      @Size(max = 80) String city,
      @Size(max = 2) String country,
      @Size(max = 40) String mobile,
      @Size(max = 40) String telephone,
      @Size(max = 160) String email,
      @Size(max = 40) String sourceCode,
      @Size(max = 10) String vrm) {}

  public record CustomerDetail(
      String publicId,
      String customerType,
      String title,
      String firstName,
      String middleName,
      String lastName,
      LocalDate dateOfBirth,
      String placeOfBirth,
      String gender,
      String drivingLicenceNumber,
      LocalDate licenceStartDate,
      LocalDate licenceExpiryDate,
      String licenceIssueNumber,
      String companyName,
      String companyRegistrationNumber,
      String vatNumber,
      String addressLine1,
      String addressLine2,
      String postcode,
      String county,
      String city,
      String country,
      String mobile,
      String telephone,
      String email,
      String sourceCode,
      List<String> vrms) {}
}
