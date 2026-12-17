package com.cargem.crm.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.TenantId;
import org.hibernate.type.SqlTypes;

/**
 * A person or company the dealership is talking to. The lead points at the customer, never copies
 * it.
 */
@Entity
@Table(name = "customers")
public class Customer {

  /** The dealership this row belongs to. Hibernate writes and filters it (ADR-096). */
  @TenantId
  @Column(name = "dealership_id", nullable = false, updatable = false)
  private Long dealershipId;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "public_id", nullable = false, updatable = false)
  private UUID publicId = UUID.randomUUID();

  @Column(name = "first_name", length = 80)
  private String firstName;

  @Column(nullable = false, length = 12)
  private String type = "INDIVIDUAL";

  @Column(name = "middle_name", length = 80)
  private String middleName;

  @Column(name = "last_name", length = 80)
  private String lastName;

  @Column(length = 20)
  private String title;

  @Column(name = "date_of_birth")
  private java.time.LocalDate dateOfBirth;

  @Column(name = "place_of_birth", length = 120)
  private String placeOfBirth;

  @Column(length = 30)
  private String gender;

  @Column(name = "driving_licence_number", length = 32)
  private String drivingLicenceNumber;

  @Column(name = "licence_start_date")
  private java.time.LocalDate licenceStartDate;

  @Column(name = "licence_expiry_date")
  private java.time.LocalDate licenceExpiryDate;

  @Column(name = "licence_issue_number", length = 20)
  private String licenceIssueNumber;

  @Column(name = "company_name", length = 160)
  private String companyName;

  @Column(name = "company_registration_number", length = 40)
  private String companyRegistrationNumber;

  @Column(name = "vat_number", length = 20)
  private String vatNumber;

  @Column(name = "address_line1", length = 160)
  private String addressLine1;

  @Column(name = "address_line2", length = 160)
  private String addressLine2;

  @Column(length = 16)
  private String postcode;

  @Column(length = 80)
  private String county;

  @Column(length = 80)
  private String city;

  // V19 declares CHAR(2) (ISO 3166-1 alpha-2); mapped as CHAR so schema validation matches.
  @JdbcTypeCode(SqlTypes.CHAR)
  // Mirrors the column's DEFAULT 'GB': Hibernate inserts every mapped column, so a null here would
  // override the database default and break NOT NULL for customers created outside the profile
  // path.
  @Column(length = 2, nullable = false)
  private String country = "GB";

  @Column(length = 40)
  private String mobile;

  @Column(length = 40)
  private String telephone;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "acquisition_source_id")
  private LeadSource acquisitionSource;

  @Column(name = "email", columnDefinition = "citext")
  private String email;

  /** The legacy primary number; populated from mobile so existing matching paths keep working. */
  @Column(name = "phone", length = 40)
  private String phone;

  @Column(name = "notes")
  private String notes;

  @Version
  @Column(name = "version", nullable = false)
  private long version;

  @Column(name = "deleted_at")
  private Instant deletedAt;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt = Instant.now();

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt = Instant.now();

  /**
   * The site where the profile was first created; null for profiles made before V22_23 (ADR-117).
   */
  @Column(name = "created_site_id", updatable = false)
  private Long createdSiteId;

  /** The staff member who created it; null for automatic capture and older profiles (ADR-117). */
  @Column(name = "created_by_user_id", updatable = false)
  private Long createdByUserId;

  protected Customer() {
    // for JPA
  }

  /** Records where and by whom the profile was created. Set once, before the first save. */
  public void recordOrigin(Long siteId, Long userId) {
    if (this.id != null) {
      throw new IllegalStateException("The origin of a saved customer is never changed");
    }
    this.createdSiteId = siteId;
    this.createdByUserId = userId;
  }

  public Long getCreatedSiteId() {
    return createdSiteId;
  }

  public Long getCreatedByUserId() {
    return createdByUserId;
  }

  public Customer(String firstName, String lastName, String email, String phone) {
    this.firstName = trim(firstName);
    this.lastName = trim(lastName);
    this.email = email == null || email.isBlank() ? null : email.trim().toLowerCase();
    this.phone = trim(phone);
    this.mobile = trim(phone);
  }

  private static String trim(String value) {
    return value == null || value.isBlank() ? null : value.trim();
  }

  /** What the CRM displays and what a template's [customer_name] resolves to. */
  public String displayName() {
    String first = firstName == null ? "" : firstName;
    String last = lastName == null ? "" : lastName;
    String full = (first + " " + last).trim();
    if (!full.isEmpty()) {
      return full;
    }
    return email != null ? email : (phone != null ? phone : "Customer");
  }

  public Long getId() {
    return id;
  }

  public UUID getPublicId() {
    return publicId;
  }

  public String getFirstName() {
    return firstName;
  }

  public String getLastName() {
    return lastName;
  }

  public String getEmail() {
    return email;
  }

  public String getPhone() {
    return phone;
  }

  public String getMobile() {
    return mobile;
  }

  public String getTelephone() {
    return telephone;
  }

  public String getTitle() {
    return title;
  }

  public String getMiddleName() {
    return middleName;
  }

  public java.time.LocalDate getDateOfBirth() {
    return dateOfBirth;
  }

  public String getPlaceOfBirth() {
    return placeOfBirth;
  }

  public String getGender() {
    return gender;
  }

  public String getDrivingLicenceNumber() {
    return drivingLicenceNumber;
  }

  public java.time.LocalDate getLicenceStartDate() {
    return licenceStartDate;
  }

  public java.time.LocalDate getLicenceExpiryDate() {
    return licenceExpiryDate;
  }

  public String getLicenceIssueNumber() {
    return licenceIssueNumber;
  }

  public String getCompanyName() {
    return companyName;
  }

  public String getCompanyRegistrationNumber() {
    return companyRegistrationNumber;
  }

  public String getVatNumber() {
    return vatNumber;
  }

  public String getAddressLine1() {
    return addressLine1;
  }

  public String getAddressLine2() {
    return addressLine2;
  }

  public String getPostcode() {
    return postcode;
  }

  public String getCounty() {
    return county;
  }

  public String getCity() {
    return city;
  }

  public String getCountry() {
    return country;
  }

  public LeadSource getAcquisitionSource() {
    return acquisitionSource;
  }

  public void setTitle(String value) {
    this.title = trim(value);
  }

  public void setMiddleName(String value) {
    this.middleName = trim(value);
  }

  public void setDateOfBirth(java.time.LocalDate value) {
    this.dateOfBirth = value;
  }

  public void setPlaceOfBirth(String value) {
    this.placeOfBirth = trim(value);
  }

  public void setGender(String value) {
    this.gender = trim(value);
  }

  public void setDrivingLicenceNumber(String value) {
    this.drivingLicenceNumber = trim(value);
  }

  public void setLicenceStartDate(java.time.LocalDate value) {
    this.licenceStartDate = value;
  }

  public void setLicenceExpiryDate(java.time.LocalDate value) {
    this.licenceExpiryDate = value;
  }

  public void setLicenceIssueNumber(String value) {
    this.licenceIssueNumber = trim(value);
  }

  public void setCompanyName(String value) {
    this.companyName = trim(value);
  }

  public void setCompanyRegistrationNumber(String value) {
    this.companyRegistrationNumber = trim(value);
  }

  public void setVatNumber(String value) {
    this.vatNumber = trim(value);
  }

  public void setAddressLine1(String value) {
    this.addressLine1 = trim(value);
  }

  public void setAddressLine2(String value) {
    this.addressLine2 = trim(value);
  }

  public void setPostcode(String value) {
    this.postcode = trim(value);
  }

  public void setCounty(String value) {
    this.county = trim(value);
  }

  public void setCity(String value) {
    this.city = trim(value);
  }

  public void setCountry(String value) {
    String trimmed = trim(value);
    this.country = trimmed == null ? "GB" : trimmed;
  }

  /**
   * The main mobile; the legacy {@code phone} column follows it so older matching keeps working.
   */
  public void setMobile(String value) {
    this.mobile = trim(value);
    this.phone = this.mobile;
  }

  /** EP-CUST-003 (ADR-104): names may be filled in after an enquiry arrived without them. */
  public void setNames(String first, String last) {
    this.firstName = trim(first);
    this.lastName = trim(last);
  }

  public void setEmail(String value) {
    this.email = value == null || value.isBlank() ? null : value.trim().toLowerCase();
  }

  public void touch(Instant now) {
    this.updatedAt = now;
  }

  public long getVersion() {
    return version;
  }

  public void setTelephone(String value) {
    this.telephone = trim(value);
  }

  public void setAcquisitionSource(LeadSource value) {
    this.acquisitionSource = value;
  }

  public String getType() {
    return type;
  }

  public void setType(String value) {
    this.type =
        trim(value) == null ? "INDIVIDUAL" : value.trim().toUpperCase(java.util.Locale.ROOT);
  }

  public String getNotes() {
    return notes;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public Long getDealershipId() {
    return dealershipId;
  }
}
