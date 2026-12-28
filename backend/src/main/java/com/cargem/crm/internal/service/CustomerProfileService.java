package com.cargem.crm.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.crm.api.CustomerDtos;
import com.cargem.crm.internal.domain.Customer;
import com.cargem.crm.internal.domain.CustomerContact;
import com.cargem.crm.internal.domain.CustomerVehicleInterest;
import com.cargem.crm.internal.domain.LeadSource;
import com.cargem.crm.internal.repo.CustomerContactRepository;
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
  private final CustomerContactRepository contacts;
  private final AuditPort audit;

  public CustomerProfileService(
      CustomerRepository customers,
      CustomerVehicleInterestRepository interests,
      LeadSourceRepository sources,
      Clock clock,
      LeadService leads,
      LeadSourceTouchRepository touches,
      IdentityPort identity,
      CustomerContactRepository contacts,
      AuditPort audit) {
    this.contacts = contacts;
    this.audit = audit;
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
    String mobile = ukPhone(request.mobile(), "mobile");
    String telephone = ukPhone(request.telephone(), "telephone");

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

    PersonNames.require(request.firstName(), request.middleName(), request.lastName());
    // The same email or number however it is typed, on the profile or as an extra contact.
    if (!holdersOf(email, mobile, telephone).isEmpty()) {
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
    long creator =
        identity
            .currentUser()
            .map(IdentityPort.CurrentUser::id)
            .orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED));
    long dealership = dealershipId();
    customer.recordOrigin(identity.siteForNewRecords(dealership, creator), creator);
    customers.save(customer);

    String vrm = normaliseVrm(request.vrm());
    if (vrm != null) {
      interests.save(new CustomerVehicleInterest(customer, vrm, true, Instant.now(clock)));
    }

    return detail(customer);
  }

  @Transactional(readOnly = true)
  public CustomerDtos.CustomerDetail byPublicId(String publicId) {
    return byPublicIdInternal(publicId);
  }

  /**
   * EP-LBC-020: a lead that arrived with no phone or email gets its customer. Details that already
   * belong to one customer link that customer, unchanged; to several, a person with the full list
   * decides (LEAD-R-12); otherwise a new customer is made from them.
   */
  @Transactional
  public com.cargem.crm.api.CrmDtos.LeadDetail addToLead(
      String leadPublicId, CustomerDtos.CreateCustomerRequest request) {
    com.cargem.crm.internal.domain.Lead lead = leads.leadWithoutCustomer(leadPublicId);
    String email = normaliseEmail(request.email());
    String mobile = ukPhone(request.mobile(), "mobile");
    String telephone = ukPhone(request.telephone(), "telephone");
    java.util.Set<Long> ids = holdersOf(email, mobile, telephone);
    if (ids.size() > 1) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED,
          "These details belong to more than one customer. Ask a sales manager to link the right one.");
    }
    Customer customer;
    if (ids.size() == 1) {
      customer = customers.getReferenceById(ids.iterator().next());
    } else {
      CustomerDtos.CustomerDetail made = create(request);
      customer =
          customers
              .findByPublicIdAndDeletedAtIsNull(java.util.UUID.fromString(made.publicId()))
              .orElseThrow();
    }
    return leads.linkCustomer(lead, customer, ids.size() == 1);
  }

  private CustomerDtos.CustomerDetail byPublicIdInternal(String publicId) {
    Customer customer =
        customers
            .findByPublicIdAndDeletedAtIsNull(java.util.UUID.fromString(publicId))
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Customer not found"));
    return detail(customer);
  }

  /** EP-CUST-003 (ADR-104): fill in or correct an existing customer's details. */
  @Transactional
  public CustomerDtos.CustomerDetail update(
      String publicId, CustomerDtos.UpdateCustomerRequest request) {
    Customer customer = require(publicId);
    if (request.version() == null || request.version() != customer.getVersion()) {
      throw new DomainException(ErrorCode.VERSION_CONFLICT);
    }
    String email = normaliseEmail(request.email());
    String mobile = ukPhone(request.mobile(), "mobile");
    String telephone = ukPhone(request.telephone(), "telephone");
    if (email != null) {
      requireNotHeldByAnother(customer, CustomerContact.Kind.EMAIL, email);
    }
    for (String phone : java.util.Arrays.asList(mobile, telephone)) {
      if (phone != null) {
        requireNotHeldByAnother(customer, CustomerContact.Kind.PHONE, phone);
      }
    }

    if (!java.util.Objects.equals(customer.getFirstName(), request.firstName())
        || !java.util.Objects.equals(customer.getLastName(), request.lastName())) {
      PersonNames.require(request.firstName(), request.lastName());
    }

    java.util.List<String> changed = new java.util.ArrayList<>();
    track(changed, "title", customer.getTitle(), request.title());
    track(changed, "firstName", customer.getFirstName(), request.firstName());
    track(changed, "middleName", customer.getMiddleName(), request.middleName());
    track(changed, "lastName", customer.getLastName(), request.lastName());
    track(changed, "companyName", customer.getCompanyName(), request.companyName());
    track(changed, "email", customer.getEmail(), email);
    track(changed, "mobile", customer.getMobile(), mobile);
    track(changed, "telephone", customer.getTelephone(), telephone);
    track(changed, "addressLine1", customer.getAddressLine1(), request.addressLine1());
    track(changed, "addressLine2", customer.getAddressLine2(), request.addressLine2());
    track(changed, "city", customer.getCity(), request.city());
    track(changed, "county", customer.getCounty(), request.county());
    track(changed, "postcode", customer.getPostcode(), request.postcode());
    String country = normaliseCountry(request.country());
    track(changed, "country", customer.getCountry(), country);
    if (!canCorrectDetails()) {
      requireOnlyBlanksFilled(customer, changed);
    }

    customer.setTitle(request.title());
    customer.setNames(request.firstName(), request.lastName());
    customer.setMiddleName(request.middleName());
    customer.setCompanyName(request.companyName());
    customer.setEmail(email);
    customer.setMobile(mobile);
    customer.setTelephone(telephone);
    customer.setAddressLine1(request.addressLine1());
    customer.setAddressLine2(request.addressLine2());
    customer.setCity(request.city());
    customer.setCounty(request.county());
    customer.setPostcode(request.postcode());
    customer.setCountry(country);
    customer.touch(Instant.now(clock));
    customers.saveAndFlush(customer);
    if (!changed.isEmpty()) {
      // Field names only: never a name, address, email or number (AGENTS §6.5).
      audit.record(
          AuditAction.CUSTOMER_UPDATED,
          "CUSTOMER",
          customer.getId(),
          null,
          "details edited",
          java.util.Map.of("fields", String.join(",", changed)));
    }
    return detail(customer);
  }

  /** EP-CUST-004: an extra phone or email. */
  @Transactional
  public CustomerDtos.CustomerDetail addContact(
      String publicId, CustomerDtos.AddContactRequest request) {
    Customer customer = require(publicId);
    CustomerContact.Kind kind = parse(CustomerContact.Kind.class, request.kind(), "kind");
    CustomerContact.Label label =
        request.label() == null || request.label().isBlank()
            ? CustomerContact.Label.OTHER
            : parse(CustomerContact.Label.class, request.label(), "label");
    String value =
        kind == CustomerContact.Kind.EMAIL
            ? normaliseEmail(request.value())
            : ukPhone(request.value(), "phone");
    if (value == null) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "A value is required");
    }
    if (ownersOf(kind, value).contains(customer.getId())) {
      throw new DomainException(
          ErrorCode.DUPLICATE_CUSTOMER,
          "This customer already has that " + kind.name().toLowerCase(Locale.ROOT));
    }
    requireNotHeldByAnother(customer, kind, value);
    long actor = identity.currentUser().orElseThrow().id();
    contacts.save(
        new CustomerContact(customer.getId(), kind, value, label, actor, Instant.now(clock)));
    audit.record(
        AuditAction.CUSTOMER_UPDATED,
        "CUSTOMER",
        customer.getId(),
        null,
        "contact added",
        java.util.Map.of("contact", "added", "kind", kind.name()));
    return detail(customer);
  }

  /** EP-CUST-005. */
  @Transactional
  public CustomerDtos.CustomerDetail removeContact(String publicId, long contactId) {
    Customer customer = require(publicId);
    CustomerContact contact =
        contacts
            .findByIdAndCustomerId(contactId, customer.getId())
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Contact not found"));
    contacts.delete(contact);
    audit.record(
        AuditAction.CUSTOMER_UPDATED,
        "CUSTOMER",
        customer.getId(),
        null,
        "contact removed",
        java.util.Map.of("contact", "removed", "kind", contact.getKind()));
    return detail(customer);
  }

  /** EP-CUST-006: who changed the profile, when and what, from the audit rows (no values). */
  @Transactional(readOnly = true)
  public java.util.List<CustomerDtos.ChangeItem> changes(String publicId) {
    Customer customer = require(publicId);
    var rows =
        audit.recentFor(
            com.cargem.audit.api.AuditAction.CUSTOMER_UPDATED, "CUSTOMER", customer.getId());
    java.util.Set<Long> actors = new java.util.HashSet<>();
    rows.forEach(
        r -> {
          if (r.actorUserId() != null) {
            actors.add(r.actorUserId());
          }
        });
    long dealership =
        identity
            .currentUser()
            .map(IdentityPort.CurrentUser::dealershipId)
            .orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED));
    java.util.Map<Long, String> names =
        actors.isEmpty() ? java.util.Map.of() : identity.displayNames(actors, dealership);
    return rows.stream()
        .map(
            r ->
                new CustomerDtos.ChangeItem(
                    r.occurredAt(),
                    r.actorUserId() == null
                        ? "System"
                        : names.getOrDefault(r.actorUserId(), "A former user"),
                    describe(r.changes())))
        .toList();
  }

  private static final java.util.Map<String, String> FIELD_WORDS =
      java.util.Map.ofEntries(
          java.util.Map.entry("firstName", "first name"),
          java.util.Map.entry("middleName", "middle name"),
          java.util.Map.entry("lastName", "last name"),
          java.util.Map.entry("dateOfBirth", "date of birth"),
          java.util.Map.entry("addressLine1", "address"),
          java.util.Map.entry("addressLine2", "address"),
          java.util.Map.entry("city", "address"),
          java.util.Map.entry("county", "address"),
          java.util.Map.entry("postcode", "address"),
          java.util.Map.entry("country", "address"),
          java.util.Map.entry("companyName", "company name"),
          java.util.Map.entry("telephone", "landline"));

  /** "Changed first name, email" or "Added a phone number": field names only. */
  static String describe(java.util.Map<String, Object> changes) {
    if (changes == null) {
      return "Changed details";
    }
    Object contact = changes.get("contact");
    if (contact != null) {
      String kind =
          "EMAIL".equals(String.valueOf(changes.get("kind"))) ? "an email" : "a phone number";
      return ("added".equals(String.valueOf(contact)) ? "Added " : "Removed ") + kind;
    }
    Object fields = changes.get("fields");
    if (fields == null) {
      return "Changed details";
    }
    java.util.LinkedHashSet<String> words = new java.util.LinkedHashSet<>();
    for (String f : String.valueOf(fields).split(",")) {
      String key = f.trim();
      if (!key.isEmpty()) {
        words.add(
            FIELD_WORDS.getOrDefault(
                key, key.replaceAll("([a-z])([A-Z])", "$1 $2").toLowerCase(java.util.Locale.ROOT)));
      }
    }
    return words.isEmpty() ? "Changed details" : "Changed " + String.join(", ", words);
  }

  private Customer require(String publicId) {
    java.util.UUID id;
    try {
      id = java.util.UUID.fromString(publicId);
    } catch (IllegalArgumentException ex) {
      throw new DomainException(ErrorCode.NOT_FOUND, "Customer not found");
    }
    return customers
        .findByPublicIdAndDeletedAtIsNull(id)
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Customer not found"));
  }

  /** Every live customer of the dealership holding this email or number, main or extra. */
  private java.util.Set<Long> ownersOf(CustomerContact.Kind kind, String value) {
    java.util.Set<Long> ids = new java.util.LinkedHashSet<>();
    if (kind == CustomerContact.Kind.EMAIL) {
      ids.addAll(customers.findIdsByEmail(value));
      ids.addAll(contacts.findCustomerIds(kind.name(), List.of(value)));
    } else {
      List<String> forms =
          value.startsWith("+") ? LeadCaptureService.phoneVariants(value) : List.of(value);
      ids.addAll(customers.findIdsByPhones(forms));
      ids.addAll(contacts.findCustomerIds(kind.name(), forms));
    }
    return ids;
  }

  private java.util.Set<Long> holdersOf(String email, String... phones) {
    java.util.Set<Long> ids = new java.util.LinkedHashSet<>();
    if (email != null) {
      ids.addAll(ownersOf(CustomerContact.Kind.EMAIL, email));
    }
    for (String phone : phones) {
      if (phone != null) {
        ids.addAll(ownersOf(CustomerContact.Kind.PHONE, phone));
      }
    }
    return ids;
  }

  /**
   * EP-CUST-010 (ADR-142): the customers who already have this email or one of these numbers, so a
   * form can fill itself from the record instead of making a second one. Whole values only: a part
   * of a number or an unfinished address finds nobody, so this cannot be used to look people up.
   */
  @Transactional(readOnly = true)
  public List<CustomerDtos.MatchedCustomer> match(CustomerDtos.CustomerMatchRequest request) {
    String email =
        notBlank(request.email()) && EMAIL.matcher(request.email().trim()).matches()
            ? normaliseEmail(request.email())
            : null;
    java.util.Set<Long> ids =
        holdersOf(email, wholePhone(request.mobile()), wholePhone(request.telephone()));
    return customers.findAllById(ids).stream()
        .map(
            c ->
                new CustomerDtos.MatchedCustomer(
                    c.getPublicId().toString(),
                    c.getTitle(),
                    c.getFirstName(),
                    c.getMiddleName(),
                    c.getLastName(),
                    c.getCompanyName(),
                    c.getEmail(),
                    c.getMobile() != null ? c.getMobile() : c.getPhone(),
                    c.getTelephone(),
                    c.getAddressLine1(),
                    c.getAddressLine2(),
                    c.getCity(),
                    c.getCounty(),
                    c.getPostcode()))
        .toList();
  }

  /** A complete number in one form, or null while it is still being typed. */
  private static String wholePhone(String value) {
    if (!notBlank(value)) {
      return null;
    }
    String digits = value.replaceAll("[^0-9]", "");
    return digits.length() < 10 || digits.length() > 15 ? null : ukPhone(value, "phone");
  }

  private void requireNotHeldByAnother(Customer customer, CustomerContact.Kind kind, String value) {
    java.util.Set<Long> owners = ownersOf(kind, value);
    owners.remove(customer.getId());
    if (!owners.isEmpty()) {
      throw new DomainException(
          ErrorCode.DUPLICATE_CUSTOMER,
          "Another customer already has this "
              + (kind == CustomerContact.Kind.EMAIL ? "email" : "number"));
    }
  }

  /** Digits as typed, then UK numbers to E.164 like intake does (INT-R-45). */
  private static String ukPhone(String value, String field) {
    String digits = normalisePhone(value, field);
    return digits == null ? null : LeadCaptureService.toE164(digits);
  }

  private static void track(
      java.util.List<String> changed, String field, String before, String after) {
    String a = before == null || before.isBlank() ? null : before.trim();
    String b = after == null || after.isBlank() ? null : after.trim();
    if (!java.util.Objects.equals(a, b)) {
      changed.add(field);
    }
  }

  private static <E extends Enum<E>> E parse(Class<E> type, String value, String field) {
    try {
      return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
    } catch (RuntimeException ex) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, field + " is not recognised");
    }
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
        customer.getVersion(),
        contacts.findByCustomerIdOrderByIdAsc(customer.getId()).stream()
            .map(
                c ->
                    new CustomerDtos.ContactItem(
                        c.getId(), c.getKind(), c.getValue(), c.getLabel()))
            .toList(),
        seesLeads ? leads.enquiriesOf(customer.getId()) : null,
        seesLeads ? sourceSummary(customer.getId()) : null,
        origin(customer));
  }

  /** ADR-117: creation site, creator and the sites the customer has dealt with. */
  private CustomerDtos.Origin origin(Customer customer) {
    long dealership = dealershipId();
    java.util.Map<Long, String> siteNames = identity.siteNames(dealership);
    String createdBy =
        customer.getCreatedByUserId() == null
            ? null
            : identity
                .displayNames(List.of(customer.getCreatedByUserId()), dealership)
                .getOrDefault(customer.getCreatedByUserId(), "A former user");
    java.util.LinkedHashSet<String> sites = new java.util.LinkedHashSet<>();
    if (customer.getCreatedSiteId() != null) {
      sites.add(siteNames.get(customer.getCreatedSiteId()));
    }
    leads.siteIdsOfCustomer(customer.getId()).forEach(id -> sites.add(siteNames.get(id)));
    sites.remove(null);
    return new CustomerDtos.Origin(
        customer.getCreatedAt(),
        customer.getCreatedSiteId() == null ? null : siteNames.get(customer.getCreatedSiteId()),
        createdBy,
        List.copyOf(sites));
  }

  private long dealershipId() {
    return identity
        .currentUser()
        .map(IdentityPort.CurrentUser::dealershipId)
        .orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED));
  }

  /** EP-CUST-007: every hand-off on the customer's leads (ADR-116). */
  @Transactional(readOnly = true)
  public List<com.cargem.crm.api.CrmDtos.CustomerAssignmentItem> assignments(String publicId) {
    return leads.customerAssignments(require(publicId).getId());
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

  /**
   * ADR-115: who may change a detail that is already there (customers.edit_details, ADR-104). A
   * person who may only create customers (customers.manage: a Sales Executive) may fill in what is
   * blank, never change or clear what is already recorded.
   */
  private boolean canCorrectDetails() {
    return identity
        .currentUser()
        .map(u -> u.permissions().contains(Permissions.CUSTOMERS_EDIT_DETAILS))
        .orElse(false);
  }

  private static void requireOnlyBlanksFilled(Customer customer, List<String> changed) {
    java.util.Map<String, String> before = new java.util.HashMap<>();
    before.put("title", customer.getTitle());
    before.put("firstName", customer.getFirstName());
    before.put("middleName", customer.getMiddleName());
    before.put("lastName", customer.getLastName());
    before.put("companyName", customer.getCompanyName());
    before.put("email", customer.getEmail());
    before.put("mobile", customer.getMobile());
    before.put("telephone", customer.getTelephone());
    before.put("addressLine1", customer.getAddressLine1());
    before.put("addressLine2", customer.getAddressLine2());
    before.put("city", customer.getCity());
    before.put("county", customer.getCounty());
    before.put("postcode", customer.getPostcode());
    before.put("country", customer.getCountry());
    for (String field : changed) {
      if (notBlank(before.get(field))) {
        throw new DomainException(
            ErrorCode.FORBIDDEN,
            "You can fill in details that are missing, but not change ones already recorded."
                + " Ask a sales manager to correct them.");
      }
    }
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
