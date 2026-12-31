package com.cargem.crm.internal.service;

import com.cargem.crm.internal.domain.Customer;
import com.cargem.crm.internal.domain.CustomerVehicleInterest;
import com.cargem.crm.internal.domain.Lead;
import com.cargem.crm.internal.domain.Lead.CustomerMatch;
import com.cargem.crm.internal.domain.LeadSource;
import com.cargem.crm.internal.domain.LeadSourceTouch;
import com.cargem.crm.internal.domain.PipelineStage;
import com.cargem.crm.internal.repo.CustomerRepository;
import com.cargem.crm.internal.repo.CustomerVehicleInterestRepository;
import com.cargem.crm.internal.repo.LeadRepository;
import com.cargem.crm.internal.repo.LeadSourceTouchRepository;
import com.cargem.crm.internal.repo.PipelineStageRepository;
import com.cargem.crm.internal.repo.StockMatchRepository;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * The one capture path for an enquiry, whoever brings it in: staff, a partner API, the lead gateway
 * or an email (MD-14, EP-LBC-003). It resolves the customer without ever merging an uncertain
 * match. ADR-135 (the client's lead flow, 2026-12-21): a new customer gets a profile and a lead; a
 * known customer with an open lead gets the enquiry on that lead (its source as a touch, its
 * registration as an extra, its message), never a second lead; a known customer whose leads are all
 * won or lost gets a new lead on the same profile. Stock is linked only on a confirmed match.
 * Callers own their transaction, audit and channel-specific records.
 */
@Service
public class LeadCaptureService {

  static final String LEAD_BOARD = "LEAD";
  static final String NEW_LEAD = "NEW_LEAD";
  private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

  /** What arrived, already validated for its channel. */
  public record Enquiry(
      String firstName,
      String lastName,
      String email,
      String phone,
      String vrm,
      LeadSource source,
      long dealershipId,
      long siteId,
      boolean sandbox,
      Instant now,
      Long staffUserId) {

    /** An enquiry captured without a staff member (partner API, email). */
    public Enquiry(
        String firstName,
        String lastName,
        String email,
        String phone,
        String vrm,
        LeadSource source,
        long dealershipId,
        long siteId,
        boolean sandbox,
        Instant now) {
      this(
          firstName, lastName, email, phone, vrm, source, dealershipId, siteId, sandbox, now, null);
    }
  }

  public enum Outcome {
    CREATED,
    ATTACHED,
    /**
     * Automatic email only: the email and phone belong to two or more customers (LEAD-R-12), so no
     * lead; a person decides (ADR-111 as amended by ADR-135).
     */
    HELD
  }

  public record Result(Lead lead, Outcome outcome, CustomerMatch match) {}

  private final CustomerRepository customers;
  private final CustomerVehicleInterestRepository interests;
  private final LeadRepository leads;
  private final PipelineStageRepository stages;
  private final LeadSourceTouchRepository touches;
  private final StockMatchRepository stock;
  private final com.cargem.crm.internal.repo.CustomerContactRepository contacts;
  private final com.cargem.crm.internal.repo.LeadRegistrationRepository registrations;
  private final LeadReturnService returns;

  public LeadCaptureService(
      CustomerRepository customers,
      CustomerVehicleInterestRepository interests,
      LeadRepository leads,
      PipelineStageRepository stages,
      LeadSourceTouchRepository touches,
      StockMatchRepository stock,
      com.cargem.crm.internal.repo.CustomerContactRepository contacts,
      com.cargem.crm.internal.repo.LeadRegistrationRepository registrations,
      LeadReturnService returns) {
    this.returns = returns;
    this.contacts = contacts;
    this.registrations = registrations;
    this.customers = customers;
    this.interests = interests;
    this.leads = leads;
    this.stages = stages;
    this.touches = touches;
    this.stock = stock;
  }

  /**
   * Creates the lead, or finds the open lead this enquiry repeats. Writes no source touch: the
   * caller does that with {@link #touch} once any intake row it owns exists.
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public Result capture(Enquiry in) {
    return capture(in, false);
  }

  /**
   * As {@link #capture(Enquiry)}; with {@code holdKnownCustomer} (automatic email), an enquiry that
   * matches two or more customers creates no lead: the result is {@code HELD} and nothing is
   * written. Otherwise, ADR-135: a known customer with an open lead gets the enquiry on it ({@code
   * ATTACHED}); without one (no lead, or every lead won or lost) a new lead opens on the same
   * profile.
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public Result capture(Enquiry in, boolean holdKnownCustomer) {
    String email = in.email();
    String phone = toE164(in.phone());
    String vrm = in.vrm();
    String first = PersonNames.orNull(in.firstName());
    String last = PersonNames.orNull(in.lastName());
    if (email == null && phone == null && first == null && vrm == null) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED,
          "An enquiry needs at least a phone, an email, a first name or a registration");
    }

    Customer customer = null;
    CustomerMatch match;
    if (email == null && phone == null) {
      match = CustomerMatch.NONE;
    } else {
      Set<Long> ids = matchIds(email, phone);
      if (ids.isEmpty()) {
        Customer created = new Customer(first, last, email, phone);
        created.recordOrigin(in.siteId(), in.staffUserId());
        customer = customers.save(created);
        match = CustomerMatch.CREATED;
      } else if (ids.size() == 1) {
        customer = customers.getReferenceById(ids.iterator().next());
        match = CustomerMatch.MATCHED;
      } else {
        // LEAD-R-12: two or more candidates. Link none, merge nothing; a person decides.
        match = CustomerMatch.AMBIGUOUS;
      }
    }

    if (match == CustomerMatch.MATCHED) {
      Lead open = openLeadFor(customer.getId(), vrm, in);
      if (open != null) {
        attach(open, customer, vrm, in);
        return new Result(open, Outcome.ATTACHED, match);
      }
    }
    if (holdKnownCustomer && match == CustomerMatch.AMBIGUOUS) {
      return new Result(null, Outcome.HELD, match);
    }

    return new Result(openNew(in, customer, match), Outcome.CREATED, match);
  }

  /**
   * ADR-161: an enquiry whose customer is already certain, such as the customer of a WhatsApp chat:
   * their open lead, or a new one on the same profile. Never looks the customer up.
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public Result captureFor(Customer customer, Enquiry in) {
    Lead open = openLeadFor(customer.getId(), in.vrm(), in);
    if (open != null) {
      attach(open, customer, in.vrm(), in);
      return new Result(open, Outcome.ATTACHED, CustomerMatch.MATCHED);
    }
    return new Result(
        openNew(in, customer, CustomerMatch.MATCHED), Outcome.CREATED, CustomerMatch.MATCHED);
  }

  /** ADR-161: a new profile and lead, chosen by a person although others share the number. */
  @Transactional(propagation = Propagation.MANDATORY)
  public Result captureAsNewCustomer(Enquiry in) {
    Customer created =
        new Customer(
            PersonNames.orNull(in.firstName()),
            PersonNames.orNull(in.lastName()),
            in.email(),
            toE164(in.phone()));
    created.recordOrigin(in.siteId(), in.staffUserId());
    Customer saved = customers.save(created);
    return new Result(
        openNew(in, saved, CustomerMatch.CREATED), Outcome.CREATED, CustomerMatch.CREATED);
  }

  private Lead openNew(Enquiry in, Customer customer, CustomerMatch match) {
    String vrm = in.vrm();
    PipelineStage stage =
        stages
            .findByBoardAndCode(LEAD_BOARD, NEW_LEAD)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "NEW_LEAD stage missing"));
    Lead lead = new Lead(customer, in.source(), stage, in.siteId(), in.now());
    lead.recordIntake(
        PersonNames.orNull(in.firstName()),
        PersonNames.orNull(in.lastName()),
        match,
        vrm,
        in.now());
    lead.setSandbox(in.sandbox());
    leads.save(lead);
    if (vrm != null && vrm.matches("[A-Z0-9]{2,10}")) {
      registrations.add(
          in.dealershipId(), lead.getId(), vrm, "ENQUIRY", in.staffUserId(), in.now());
    }

    if (customer != null
        && vrm != null
        && vrm.length() >= 2
        && !interests.existsByCustomerIdAndVrm(customer.getId(), vrm)) {
      interests.save(new CustomerVehicleInterest(customer, vrm, false, in.now()));
    }
    if (vrm != null && !in.sandbox()) {
      stock
          .findSingleVehicle(in.dealershipId(), vrm)
          .ifPresent(vehicle -> stock.link(in.dealershipId(), lead.getId(), vehicle));
    }
    return lead;
  }

  /**
   * Customers holding this normalised email or E.164 phone, as a main or an extra contact
   * (FR-CRM-057, ADR-104). The dealership filter applies through the tenant scope.
   */
  public Set<Long> matchIds(String email, String phone) {
    Set<Long> ids = new LinkedHashSet<>();
    if (email != null) {
      ids.addAll(customers.findIdsByEmail(email));
      ids.addAll(contacts.findCustomerIds("EMAIL", List.of(email.toLowerCase(Locale.ROOT))));
    }
    if (phone != null) {
      ids.addAll(customers.findIdsByPhones(phoneVariants(phone)));
      ids.addAll(contacts.findCustomerIds("PHONE", phoneVariants(phone)));
    }
    return ids;
  }

  /** Records one arrival from a source. Append-only (INT-R-47). */
  @Transactional(propagation = Propagation.MANDATORY)
  public void touch(
      Lead lead,
      LeadSource source,
      LeadSourceTouch.Channel channel,
      Long intakeId,
      Long ingestionId,
      Long actorId,
      Instant now) {
    touches.save(
        new LeadSourceTouch(
            lead.getId(),
            lead.getCustomer() == null ? null : lead.getCustomer().getId(),
            source.getId(),
            channel,
            intakeId,
            ingestionId,
            now,
            actorId));
  }

  /**
   * UK numbers to E.164 (INT-R-45): {@code 07700 900123}, {@code 447700900123}, {@code 0044…} and
   * {@code +44 (0)7700…} all become {@code +447700900123}. A number that cannot be read as UK or
   * international is kept as given, digits only.
   */
  static String toE164(String digits) {
    if (digits == null) {
      return null;
    }
    String d = digits;
    if (d.startsWith("00")) {
      d = "+" + d.substring(2);
    }
    if (d.startsWith("+440")) {
      d = "+44" + d.substring(4);
    }
    if (d.startsWith("+")) {
      return d;
    }
    if (d.startsWith("44") && d.length() == 12) {
      return "+" + d;
    }
    if (d.startsWith("0") && d.length() == 11) {
      return "+44" + d.substring(1);
    }
    return d;
  }

  /**
   * The forms a stored number may have, for matching: profiles store numbers as typed, so a UK
   * number is looked up as {@code +44…}, {@code 0…}, {@code 44…} and the longer international
   * forms.
   */
  static List<String> phoneVariants(String e164) {
    if (e164.startsWith("+44") && e164.length() > 3) {
      String national = e164.substring(3);
      return List.of(e164, "0" + national, "44" + national, "0044" + national, "+440" + national);
    }
    return List.of(e164);
  }

  /**
   * The digits to look for when a phone, or part of one, is typed into a search: without the
   * leading {@code 0}, {@code 44} or {@code 0044}, so {@code 07700 900} finds {@code
   * +447700900123}. Null when the text is not a phone or has fewer than three digits to go on.
   */
  static String phoneTail(String typed) {
    if (typed == null || !typed.matches("[0-9+()\\-. ]+")) {
      return null;
    }
    String digits = typed.replaceAll("[^0-9]", "").replaceFirst("^(?:0044|44|0)0?", "");
    return digits.length() < 3 ? null : digits;
  }

  static String normaliseEmail(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    String email = value.trim().toLowerCase(Locale.ROOT);
    if (!EMAIL.matcher(email).matches()) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "email is not a valid address");
    }
    return email;
  }

  /**
   * Digits and a leading {@code +}; the same form customer profiles store (CustomerProfileService).
   */
  static String normalisePhone(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    String digits = value.replaceAll("[^0-9+]", "");
    if (digits.startsWith("+")) {
      digits = "+" + digits.substring(1).replace("+", "");
    }
    String bare = digits.replace("+", "");
    if (bare.length() < 7 || bare.length() > 15) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "phone is not a valid number");
    }
    return digits;
  }

  static String normaliseVrm(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    String vrm = value.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
    if (vrm.isEmpty()) {
      return null;
    }
    if (vrm.length() > 10) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "registration is too long");
    }
    return vrm;
  }

  /**
   * ADR-135: the open lead a known customer's enquiry belongs on: the one already about this
   * registration, else the newest. Null when the customer has no open lead (none, or all won or
   * lost), which opens a new lead on the same profile.
   */
  private Lead openLeadFor(long customerId, String vrm, Enquiry in) {
    List<Lead> open = leads.findOpenByCustomer(customerId, in.sandbox());
    if (open.isEmpty()) {
      return null;
    }
    if (vrm != null) {
      for (Lead lead : open) {
        if (vrm.equals(lead.getVehicleVrm())
            || registrations.has(in.dealershipId(), lead.getId(), vrm)) {
          return lead;
        }
      }
    }
    return open.get(0);
  }

  /**
   * ADR-135 rule 2a: the enquiry's registration joins the open lead as an extra; the lead's own
   * stays primary, and the source it came in on stays its source. A lead with no registration yet
   * takes this one as primary. It is a vehicle of interest of the customer as well, and is linked
   * to stock on a confirmed single match. A lead hidden from the board is back on it, whether or
   * not the enquiry names a car (ADR-163).
   */
  private void attach(Lead lead, Customer customer, String vrm, Enquiry in) {
    returns.customerBack(lead, in.now());
    if (vrm == null || !vrm.matches("[A-Z0-9]{2,10}")) {
      return;
    }
    String primary = lead.getVehicleVrm();
    // A lead captured before V22_36 has its registration on the lead row only.
    if (primary != null && primary.matches("[A-Z0-9]{2,10}")) {
      registrations.add(
          in.dealershipId(), lead.getId(), primary, "ENQUIRY", null, lead.getCreatedAt());
    }
    registrations.add(in.dealershipId(), lead.getId(), vrm, "ENQUIRY", in.staffUserId(), in.now());
    if (primary == null) {
      lead.choosePrimaryRegistration(vrm, in.now());
    }
    if (!interests.existsByCustomerIdAndVrm(customer.getId(), vrm)) {
      interests.save(new CustomerVehicleInterest(customer, vrm, false, in.now()));
    }
    if (!in.sandbox()) {
      stock
          .findSingleVehicle(in.dealershipId(), vrm)
          .ifPresent(vehicle -> stock.link(in.dealershipId(), lead.getId(), vehicle));
    }
  }
}
