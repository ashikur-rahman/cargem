package com.cargem.crm.internal.service;

import com.cargem.crm.api.CustomerDtos;
import com.cargem.crm.internal.domain.Customer;
import com.cargem.crm.internal.domain.CustomerVehicleInterest;
import com.cargem.crm.internal.domain.LeadSource;
import com.cargem.crm.internal.repo.CustomerRepository;
import com.cargem.crm.internal.repo.CustomerVehicleInterestRepository;
import com.cargem.crm.internal.repo.LeadSourceRepository;
import com.cargem.crm.internal.repo.LeadSourceTouchRepository;
import com.cargem.identity.api.IdentityPort;
import com.cargem.identity.api.Permissions;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Customer profile creation and read. A profile is unique on a verified email or mobile number
 * (ENG-R-1…3, Q-034); the source is the existing lead-source catalogue and a VRM is a separate
 * interest row, never a column on the customer.
 */
@Service
public class CustomerProfileService {

  private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
  private static final Pattern VRM = Pattern.compile("^[A-Z0-9]{2,10}$");

  private final CustomerRepository customers;
  private final CustomerVehicleInterestRepository interests;
  private final LeadSourceRepository sources;
  private final Clock clock;
  private final LeadService leads;
  private final LeadSourceTouchRepository touches;
  private final IdentityPort identity;

  public CustomerProfileService(
      CustomerRepository customers,
      CustomerVehicleInterestRepository interests,
      LeadSourceRepository sources,
      Clock clock,
      LeadService leads,
      LeadSourceTouchRepository touches,
      IdentityPort identity) {
    this.customers = customers;
    this.interests = interests;
    this.sources = sources;
    this.clock = clock;
    this.leads = leads;
    this.touches = touches;
    this.identity = identity;
  }

  @Transactional
  public CustomerDtos.CustomerDetail create(CustomerDtos.CreateCustomerRequest request) {
    String email = normaliseEmail(request.email());
    String mobile = normalisePhone(request.mobile(), "mobile");
    String telephone = normalisePhone(request.telephone(), "telephone");

    boolean hasName =
        notBlank(request.firstName())
            || notBlank(request.middleName())
            || notBlank(request.lastName())
            || notBlank(request.companyName());
    if (!hasName) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "A person name or company name is required");
    }
    if (email == null && mobile == null && telephone == null) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "At least one of mobile, telephone or email is required");
    }

    if (email != null && customers.findFirstByEmailAndDeletedAtIsNull(email).isPresent()) {
      throw new DomainException(ErrorCode.DUPLICATE_CUSTOMER);
    }
    if (mobile != null
        && (customers.findFirstByMobileAndDeletedAtIsNull(mobile).isPresent()
            || customers.findFirstByPhoneAndDeletedAtIsNull(mobile).isPresent())) {
      throw new DomainException(ErrorCode.DUPLICATE_CUSTOMER);
    }

    LocalDate today = LocalDate.now(clock);
    if (request.dateOfBirth() != null && request.dateOfBirth().isAfter(today)) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "dateOfBirth cannot be in the future");
    }
    if (request.licenceStartDate() != null
        && request.licenceExpiryDate() != null
        && request.licenceStartDate().isAfter(request.licenceExpiryDate())) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "licenceStartDate must not be after licenceExpiryDate");
    }

    LeadSource source = null;
    if (notBlank(request.sourceCode())) {
      source =
          sources
              .findByCodeAndActiveTrue(request.sourceCode().trim().toUpperCase(Locale.ROOT))
              .orElseThrow(
                  () -> new DomainException(ErrorCode.VALIDATION_FAILED, "Unknown lead source"));
    }

    Customer customer = new Customer(request.firstName(), request.lastName(), email, mobile);
    customer.setType(normaliseType(request.customerType()));
    customer.setTitle(request.title());
    customer.setMiddleName(request.middleName());
    customer.setDateOfBirth(request.dateOfBirth());
    customer.setPlaceOfBirth(request.placeOfBirth());
    customer.setGender(request.gender());
    customer.setDrivingLicenceNumber(request.drivingLicenceNumber());
    customer.setLicenceStartDate(request.licenceStartDate());
    customer.setLicenceExpiryDate(request.licenceExpiryDate());
    customer.setLicenceIssueNumber(request.licenceIssueNumber());
    customer.setCompanyName(request.companyName());
    customer.setCompanyRegistrationNumber(request.companyRegistrationNumber());
    customer.setVatNumber(request.vatNumber());
    customer.setAddressLine1(request.addressLine1());
    customer.setAddressLine2(request.addressLine2());
    customer.setPostcode(request.postcode());
    customer.setCounty(request.county());
    customer.setCity(request.city());
    customer.setCountry(normaliseCountry(request.country()));
    customer.setTelephone(telephone);
    customer.setAcquisitionSource(source);
    customers.save(customer);

    String vrm = normaliseVrm(request.vrm());
    if (vrm != null) {
      interests.save(new CustomerVehicleInterest(customer, vrm, true, Instant.now(clock)));
    }

    return detail(customer);
  }

  @Transactional(readOnly = true)
  public CustomerDtos.CustomerDetail byPublicId(String publicId) {
    Customer customer =
        customers
            .findByPublicIdAndDeletedAtIsNull(java.util.UUID.fromString(publicId))
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Customer not found"));
    return detail(customer);
  }

  private CustomerDtos.CustomerDetail detail(Customer customer) {
    boolean seesLeads = canSeeLeads();
    List<String> vrms =
        interests.findByCustomerIdOrderByCreatedAtAsc(customer.getId()).stream()
            .map(CustomerVehicleInterest::getVrm)
            .toList();
    return new CustomerDtos.CustomerDetail(
        customer.getPublicId().toString(),
        customer.getType(),
        customer.getTitle(),
        customer.getFirstName(),
        customer.getMiddleName(),
        customer.getLastName(),
        customer.getDateOfBirth(),
        customer.getPlaceOfBirth(),
        customer.getGender(),
        customer.getDrivingLicenceNumber(),
        customer.getLicenceStartDate(),
        customer.getLicenceExpiryDate(),
        customer.getLicenceIssueNumber(),
        customer.getCompanyName(),
        customer.getCompanyRegistrationNumber(),
        customer.getVatNumber(),
        customer.getAddressLine1(),
        customer.getAddressLine2(),
        customer.getPostcode(),
        customer.getCounty(),
        customer.getCity(),
        customer.getCountry(),
        customer.getMobile(),
        customer.getTelephone(),
        customer.getEmail(),
        customer.getAcquisitionSource() == null ? null : customer.getAcquisitionSource().getCode(),
        vrms,
        seesLeads ? leads.enquiriesOf(customer.getId()) : null,
        seesLeads ? sourceSummary(customer.getId()) : null);
  }

  private List<CustomerDtos.SourceSummaryItem> sourceSummary(long customerId) {
    return touches.summariseForCustomer(customerId).stream()
        .map(
            row ->
                new CustomerDtos.SourceSummaryItem(
                    sources.findById(row.getSourceId()).map(LeadSource::getCode).orElse(null),
                    row.getTouches(),
                    row.getFirstTouchedAt(),
                    row.getLastTouchedAt()))
        .toList();
  }

  /** The customer 360 shows enquiries only to someone who may see leads (crm.view_lead). */
  private boolean canSeeLeads() {
    return identity
        .currentUser()
        .map(u -> u.permissions().contains(Permissions.CRM_VIEW_LEAD))
        .orElse(false);
  }

  static String normaliseEmail(String value) {
    if (!notBlank(value)) {
      return null;
    }
    String email = value.trim().toLowerCase(Locale.ROOT);
    if (!EMAIL.matcher(email).matches()) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "email is not a valid address");
    }
    return email;
  }

  static String normalisePhone(String value, String field) {
    if (!notBlank(value)) {
      return null;
    }
    String digits = value.replaceAll("[^0-9+]", "");
    String bare = digits.replace("+", "");
    if (bare.length() < 7 || bare.length() > 15) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, field + " is not a valid number");
    }
    return digits;
  }

  static String normaliseVrm(String value) {
    if (!notBlank(value)) {
      return null;
    }
    String vrm = value.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
    if (!VRM.matcher(vrm).matches()) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "vrm is not a valid registration");
    }
    return vrm;
  }

  static String normaliseType(String value) {
    if (!notBlank(value)) {
      return "INDIVIDUAL";
    }
    String type = value.trim().toUpperCase(Locale.ROOT);
    if (!type.equals("INDIVIDUAL") && !type.equals("TRADE")) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "customerType must be INDIVIDUAL or TRADE");
    }
    return type;
  }

  static String normaliseCountry(String value) {
    if (!notBlank(value)) {
      return "GB";
    }
    String country = value.trim().toUpperCase(Locale.ROOT);
    if (country.length() != 2) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "country must be an ISO 3166-1 two-letter code");
    }
    return country;
  }

  private static boolean notBlank(String value) {
    return value != null && !value.isBlank();
  }
}
