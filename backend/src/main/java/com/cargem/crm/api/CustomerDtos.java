package com.cargem.crm.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Size;
import java.time.Instant;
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
      List<String> vrms,
      long version,
      List<ContactItem> contacts,
      // Customer 360 (EP-CUST-002, MD-14). Absent, not null, without crm.view_lead.
      @JsonInclude(JsonInclude.Include.NON_NULL) List<CrmDtos.EnquiryItem> enquiries,
      @JsonInclude(JsonInclude.Include.NON_NULL) List<SourceSummaryItem> sources,
      // ADR-117: where the one dealership-wide profile began and which sites have dealt with it.
      Origin origin) {}

  /**
   * ADR-117 (meeting §9.7): creation site and creator are null for profiles made before V22_23 or
   * captured automatically; {@code sites} are the sites of the customer's enquiries, oldest first.
   */
  public record Origin(
      java.time.Instant createdAt, String createdSite, String createdBy, List<String> sites) {}

  /** An extra phone or email (EP-CUST-004, ADR-104). */
  public record ContactItem(long id, String kind, String value, String label) {}

  /** EP-CUST-006: one change to the profile, in a few words. Never the old or new values. */
  public record ChangeItem(java.time.Instant at, String by, String what) {}

  /** EP-CUST-003: the editable details; a field sent empty is cleared. */
  public record UpdateCustomerRequest(
      @Size(max = 20) String title,
      @Size(max = 80) String firstName,
      @Size(max = 80) String middleName,
      @Size(max = 80) String lastName,
      @Size(max = 160) String companyName,
      @Size(max = 254) String email,
      @Size(max = 40) String mobile,
      @Size(max = 40) String telephone,
      @Size(max = 160) String addressLine1,
      @Size(max = 160) String addressLine2,
      @Size(max = 80) String city,
      @Size(max = 80) String county,
      @Size(max = 16) String postcode,
      @Size(max = 2) String country,
      Long version) {}

  /** EP-CUST-004. */
  public record AddContactRequest(
      @jakarta.validation.constraints.NotBlank String kind,
      @jakarta.validation.constraints.NotBlank @Size(max = 254) String value,
      String label) {}

  /** A source that has touched the customer through any of their leads (INT-R-47). */
  public record SourceSummaryItem(
      String sourceCode, long touches, Instant firstTouchedAt, Instant lastTouchedAt) {}

  /**
   * EP-CUST-008: one row of the customer list (ADR-128). {@code vrms} are the registrations of
   * interest from the profile and from every lead; {@code sources} every lead source that brought
   * the customer in.
   */
  public record DirectoryItem(
      String publicId,
      String name,
      String address,
      String postcode,
      String mobile,
      String telephone,
      String email,
      List<String> vrms,
      List<String> sources,
      long leads,
      long openLeads,
      Instant lastEnquiryAt) {}

  /** EP-CUST-008: a page of the customer list. */
  public record DirectoryPage(List<DirectoryItem> data, int page, int size, long total) {}

  /** EP-CUST-010: what has been typed so far; a value that is not complete is ignored. */
  public record CustomerMatchRequest(
      @jakarta.validation.constraints.Size(max = 160) String email,
      @jakarta.validation.constraints.Size(max = 40) String mobile,
      @jakarta.validation.constraints.Size(max = 40) String telephone) {}

  /** EP-CUST-010: the details a form fills in from a customer who is already here. */
  public record MatchedCustomer(
      String publicId,
      String title,
      String firstName,
      String middleName,
      String lastName,
      String companyName,
      String email,
      String mobile,
      String telephone,
      String addressLine1,
      String addressLine2,
      String city,
      String county,
      String postcode) {}
}
