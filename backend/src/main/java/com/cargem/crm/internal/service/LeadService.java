package com.cargem.crm.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.crm.api.CrmDtos;
import com.cargem.crm.internal.domain.Customer;
import com.cargem.crm.internal.domain.Lead;
import com.cargem.crm.internal.domain.LeadAssignment;
import com.cargem.crm.internal.domain.LeadSource;
import com.cargem.crm.internal.domain.LeadSourceTouch;
import com.cargem.crm.internal.domain.LeadStageHistory;
import com.cargem.crm.internal.domain.LostReason;
import com.cargem.crm.internal.domain.PipelineStage;
import com.cargem.crm.internal.repo.CustomerRepository;
import com.cargem.crm.internal.repo.LeadAssignmentRepository;
import com.cargem.crm.internal.repo.LeadRepository;
import com.cargem.crm.internal.repo.LeadSourceRepository;
import com.cargem.crm.internal.repo.LeadSourceTouchRepository;
import com.cargem.crm.internal.repo.LeadStageHistoryRepository;
import com.cargem.crm.internal.repo.LostReasonRepository;
import com.cargem.crm.internal.repo.PipelineStageRepository;
import com.cargem.crm.internal.repo.StockMatchRepository;
import com.cargem.identity.api.IdentityPort;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The lead board and the lead screen.
 *
 * <p>Scope is decided by capability, never by a role name: an actor who may assign leads must be
 * able to see the board, so {@code crm.assign_lead} is the "sees all" signal. Everyone else sees
 * only their own leads. Roles are consulted for nothing.
 */
@Service
public class LeadService {

  private static final String LEAD_BOARD = "LEAD";

  /** The lost list is cut here and says how many there are; the board has no limit (ADR-142). */
  private static final int MAX_LOST_ROWS = 500;

  private final LeadRepository leads;
  private final CustomerRepository customers;
  private final LeadSourceRepository sources;
  private final PipelineStageRepository stages;
  private final LostReasonRepository lostReasons;
  private final LeadStageHistoryRepository history;
  private final LeadAssignmentRepository assignments;
  private final IdentityPort identity;
  private final AuditPort audit;
  private final Clock clock;
  private final LeadCaptureService capture;
  private final LeadSourceTouchRepository touches;
  private final StockMatchRepository stock;
  private final ActivityService activities;
  private final com.cargem.crm.internal.repo.LeadRegistrationRepository registrations;
  private final com.cargem.crm.internal.repo.CustomerVehicleInterestRepository interests;
  private final LeadReservationService reservations;
  private final StageDetailsService stageDetails;
  private final LeadTemperatureService temperatures;

  public LeadService(
      LeadRepository leads,
      CustomerRepository customers,
      LeadSourceRepository sources,
      PipelineStageRepository stages,
      LostReasonRepository lostReasons,
      LeadStageHistoryRepository history,
      LeadAssignmentRepository assignments,
      IdentityPort identity,
      AuditPort audit,
      Clock clock,
      LeadCaptureService capture,
      LeadSourceTouchRepository touches,
      StockMatchRepository stock,
      ActivityService activities,
      com.cargem.crm.internal.repo.LeadRegistrationRepository registrations,
      com.cargem.crm.internal.repo.CustomerVehicleInterestRepository interests,
      LeadReservationService reservations,
      StageDetailsService stageDetails,
      LeadTemperatureService temperatures) {
    this.temperatures = temperatures;
    this.reservations = reservations;
    this.stageDetails = stageDetails;
    this.registrations = registrations;
    this.interests = interests;
    this.leads = leads;
    this.customers = customers;
    this.sources = sources;
    this.stages = stages;
    this.lostReasons = lostReasons;
    this.history = history;
    this.assignments = assignments;
    this.identity = identity;
    this.audit = audit;
    this.clock = clock;
    this.capture = capture;
    this.touches = touches;
    this.activities = activities;
    this.stock = stock;
  }

  // --- Reads ---------------------------------------------------------------

  @Transactional(readOnly = true)
  public CrmDtos.LeadBoard board(boolean includeHidden) {
    Instant now = clock.instant();
    Long scope = canSeeAll() ? null : actorId();
    // Hidden leads are for those who may hide them (crm.assign_lead); anyone else never sees them.
    boolean withHidden = includeHidden && canSeeAll();
    List<PipelineStage> configured = stages.findByBoardAndActiveTrueOrderByPositionAsc(LEAD_BOARD);
    List<Lead> open = leads.findBoard(scope, withHidden);

    Map<Long, List<Lead>> byStage =
        open.stream().collect(Collectors.groupingBy(l -> l.getStage().getId()));

    Map<Long, String> names = namesOf(open.stream().map(Lead::getAssignedUserId).toList());
    // Registration, site and next follow-up on each card (client 17 Dec, board restyle).
    Map<Long, String> sites = identity.siteNames(dealershipId());
    Map<Long, Instant> nextDue = activities.nextDueByLead(open.stream().map(Lead::getId).toList());
    // ADR-136: "£99 reserved" on a reserved lead, "Reserved elsewhere" on the others of that car.
    List<Long> ids = open.stream().map(Lead::getId).toList();
    Map<Long, CrmDtos.ReservationItem> reserved = reservations.markers(dealershipId(), ids);
    Markers markers =
        new Markers(reserved, boardElsewhere(ids), temperatures.of(dealershipId(), open, reserved));
    List<CrmDtos.BoardColumn> columns =
        configured.stream()
            .map(
                stage -> {
                  List<Lead> inStage = byStage.getOrDefault(stage.getId(), List.of());
                  return new CrmDtos.BoardColumn(
                      stage.getCode(),
                      stage.getLabel(),
                      stage.getPosition(),
                      stage.getMaxDays(),
                      inStage.size(),
                      inStage.stream()
                          .map(lead -> card(lead, now, names, sites, nextDue, markers))
                          .toList(),
                      stage.getTargetHours());
                })
            .toList();

    return new CrmDtos.LeadBoard(columns, open.stream().filter(Lead::isOpen).count(), now);
  }

  /** EP-LBC-025: lost leads, scoped as the board is (a salesperson sees only their own). */
  @Transactional(readOnly = true)
  public CrmDtos.LostLeads lost() {
    Instant now = clock.instant();
    Long scope = canSeeAll() ? null : actorId();
    List<Lead> lost = leads.findLost(scope, PageRequest.of(0, MAX_LOST_ROWS));
    Map<Long, String> names = namesOf(lost.stream().map(Lead::getAssignedUserId).toList());
    Map<Long, String> sites = identity.siteNames(dealershipId());
    return new CrmDtos.LostLeads(
        leads.countLost(scope),
        lost.stream().map(lead -> card(lead, now, names, sites, Map.of(), Markers.NONE)).toList());
  }

  @Transactional(readOnly = true)
  public CrmDtos.LeadDetail detail(String publicId) {
    Lead lead = requireLead(publicId);
    requireVisible(lead);
    PipelineStage stage = lead.getStage();
    Instant now = clock.instant();

    var stageRows = history.findByLeadIdOrderByEnteredAtDesc(lead.getId());

    var assignmentRows = assignments.findByLeadIdOrderByAssignedAtDesc(lead.getId());
    List<Long> people = new java.util.ArrayList<>();
    people.add(lead.getAssignedUserId());
    stageRows.forEach(h -> people.add(h.getActorUserId()));
    assignmentRows.forEach(
        a -> {
          people.add(a.getFromUserId());
          people.add(a.getToUserId());
          people.add(a.getActorUserId());
        });
    LeadReservationService.Deposits paid =
        reservations.depositsOf(dealershipId(), List.of(lead.getId()));
    people.addAll(paid.people());
    Map<Long, String> names = namesOf(people);
    Map<Long, String> siteNames = identity.siteNames(dealershipId());
    List<CrmDtos.AssignmentItem> assignmentItems =
        assignmentItems(assignmentRows, names, siteNames);
    List<CrmDtos.StageHistoryItem> stageHistory =
        stageRows.stream()
            .map(
                h ->
                    new CrmDtos.StageHistoryItem(
                        stageCode(h.getFromStageId()),
                        stageCode(h.getToStageId()),
                        h.getEnteredAt(),
                        h.getActorUserId(),
                        h.getReason(),
                        h.getContactChannels().isEmpty() ? null : h.getContactChannels(),
                        h.getNote(),
                        names.get(h.getActorUserId()),
                        h.getActorRole(),
                        h.getSiteId() == null ? null : siteNames.get(h.getSiteId())))
            .toList();

    Customer customer = lead.getCustomer();
    Map<Long, String> sourceCodes = new java.util.HashMap<>();
    List<CrmDtos.SourceTouchItem> touchItems =
        touches.findByLeadIdOrderByTouchedAtAsc(lead.getId()).stream()
            .map(
                t ->
                    new CrmDtos.SourceTouchItem(
                        sourceCodes.computeIfAbsent(t.getSourceId(), this::sourceCode),
                        t.getChannel(),
                        t.getTouchedAt()))
            .toList();
    List<CrmDtos.EnquiryItem> enquiries =
        customer == null ? List.of() : enquiriesOf(customer.getId());
    var registrationRows = registrations.list(dealershipId(), lead.getId());
    Map<Long, String> addedBy = namesOf(registrationRows.stream().map(r -> r.addedBy()).toList());
    List<CrmDtos.RegistrationItem> registrationItems =
        registrationRows.stream()
            .map(
                r ->
                    new CrmDtos.RegistrationItem(
                        r.vrm(),
                        r.vrm().equals(lead.getVehicleVrm()),
                        r.origin(),
                        r.addedAt(),
                        addedBy.get(r.addedBy())))
            .toList();

    long dealership = dealershipId();
    CrmDtos.ReservationItem reservation =
        reservations.markers(dealership, List.of(lead.getId())).get(lead.getId());
    LeadTemperatureService.Reading temperature = temperatureOf(lead, reservation);
    List<CrmDtos.ReservedElsewhere> reservedElsewhere = reservedElsewhere(dealership, lead);
    List<CrmDtos.OpenOnRegistration> openElsewhere = openElsewhere(dealership, lead, reservation);

    return new CrmDtos.LeadDetail(
        lead.getPublicId().toString(),
        lead.displayName(),
        customer == null ? null : customer.getEmail(),
        customer == null ? null : customer.getPhone(),
        lead.getSource().getCode(),
        stage.getCode(),
        stage.getLabel(),
        stage.getMaxDays(),
        StageAgeing.daysBetween(lead.getEnteredStageAt(), now),
        StageAgeing.daysRemaining(lead.getEnteredStageAt(), stage.getMaxDays(), now),
        ageing(lead, now),
        lead.getAssignedUserId(),
        temperature == null ? null : temperature.level().name(),
        lead.isDoNotContact(),
        lead.getWonAt(),
        lead.getLostAt(),
        lead.getLostReason() == null ? null : lead.getLostReason().getCode(),
        lead.getNotes(),
        lead.getCreatedAt(),
        stageHistory,
        assignmentItems,
        customer == null ? null : customer.getPublicId().toString(),
        lead.getCustomerMatch(),
        lead.getIntakeFirstName(),
        lead.getIntakeLastName(),
        lead.getVehicleVrm(),
        stock.isLinked(lead.getId()),
        touchItems,
        enquiries,
        names.get(lead.getAssignedUserId()),
        lead.isBoardHidden(),
        null,
        lead.getIntakeVehicleVrm(),
        registrationItems,
        reservation,
        reservedElsewhere,
        openElsewhere,
        lead.isOpen() ? stageDetails.onRecord(lead) : null,
        paid.of(lead.getId(), names),
        temperature == null ? null : temperature.info());
  }

  /** ADR-149: null on a closed lead. */
  private LeadTemperatureService.Reading temperatureOf(
      Lead lead, CrmDtos.ReservationItem reservation) {
    Map<Long, CrmDtos.ReservationItem> reserved =
        reservation == null ? Map.of() : Map.of(lead.getId(), reservation);
    return temperatures.of(dealershipId(), List.of(lead), reserved).get(lead.getId());
  }

  /**
   * EP-LBC-034 (ADR-149, user 29 Dec 09:49): a person marks an open lead hot, warm or cold, or
   * hands it back to the system. A hot lead marked cold needs a reason (CRM-R-99).
   */
  @Transactional
  public CrmDtos.LeadDetail markTemperature(
      String publicId, CrmDtos.MarkTemperatureRequest request) {
    Lead lead = requireVisibleLead(publicId);
    requireOpen(lead);
    Lead.Temperature wanted = null;
    if (request.temperature() != null && !request.temperature().isBlank()) {
      try {
        wanted =
            Lead.Temperature.valueOf(
                request.temperature().trim().toUpperCase(java.util.Locale.ROOT));
      } catch (IllegalArgumentException ex) {
        throw new DomainException(
            ErrorCode.VALIDATION_FAILED, "A lead is hot, warm or cold, or automatic");
      }
    }
    String reason =
        request.reason() == null || request.reason().isBlank() ? null : request.reason().trim();
    Lead.Temperature before =
        temperatureOf(
                lead, reservations.markers(dealershipId(), List.of(lead.getId())).get(lead.getId()))
            .level();
    if (before == Lead.Temperature.HOT && wanted == Lead.Temperature.COLD && reason == null) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "Give a reason for marking a hot lead cold");
    }
    lead.markTemperature(wanted, actorId(), reason, clock.instant());
    // Now, not at commit: the reply reads the mark from the database.
    leads.saveAndFlush(lead);
    audit.record(
        AuditAction.LEAD_TEMPERATURE_CHANGED,
        "LEAD",
        lead.getId(),
        null,
        null,
        Map.of(
            "from",
            before.name(),
            "to",
            wanted == null ? "AUTOMATIC" : wanted.name(),
            "reasonGiven",
            reason != null));
    return detail(publicId);
  }

  /**
   * ADR-136, user 21 Dec 15:29: each card's reservations on other leads for its car, one per
   * reserving lead, at most five, newest first: "Reserved by" and the first four letters of who
   * holds it. Never that lead or its customer.
   */
  private Map<Long, List<CrmDtos.ReservedElsewhere>> boardElsewhere(List<Long> ids) {
    var rows = reservations.elsewhereOf(dealershipId(), ids);
    Map<Long, String> holders =
        namesOf(rows.stream().map(r -> r.reservingAssignedUserId()).toList());
    Map<Long, List<CrmDtos.ReservedElsewhere>> out = new java.util.HashMap<>();
    java.util.Set<String> seen = new java.util.HashSet<>();
    for (var r : rows) {
      List<CrmDtos.ReservedElsewhere> list =
          out.computeIfAbsent(r.forLeadId(), k -> new java.util.ArrayList<>());
      if (list.size() == 5 || !seen.add(r.forLeadId() + "/" + r.reservingLeadId())) {
        continue;
      }
      list.add(
          new CrmDtos.ReservedElsewhere(
              r.vrm(),
              LeadReservationService.money(r.amount()),
              r.reservedAt(),
              null,
              null,
              LeadReservationService.heldBy(holders.get(r.reservingAssignedUserId()))));
    }
    return out;
  }

  /**
   * ADR-136, user 21 Dec 15:29: on an open lead, the other open leads on its car: the first four
   * letters of who holds each (never its customer), whether it is reserved too, and a link for a
   * caller who may open it. The car is the reserved one on a reserved lead, else the lead's own
   * registration (user 22 Dec: every open lead shows them, not only a reserved one).
   */
  private List<CrmDtos.OpenOnRegistration> openElsewhere(
      long dealership, Lead lead, CrmDtos.ReservationItem reservation) {
    String vrm = reservation != null ? reservation.registration() : lead.getVehicleVrm();
    if (vrm == null || !lead.isOpen()) {
      return List.of();
    }
    var rows = reservations.openOn(dealership, lead.getId(), vrm, lead.isSandbox());
    Map<Long, String> holders = namesOf(rows.stream().map(r -> r.assignedUserId()).toList());
    Long scope = visibilityScope();
    return rows.stream()
        .map(
            r ->
                new CrmDtos.OpenOnRegistration(
                    vrm,
                    LeadReservationService.heldBy(holders.get(r.assignedUserId())),
                    r.reserved(),
                    scope == null || scope.equals(r.assignedUserId())
                        ? r.publicId().toString()
                        : null))
        .toList();
  }

  /**
   * ADR-136: the reservations on other open, reserved leads for one of this lead's registrations,
   * at most five, newest first: who holds each (never its customer), and a link for a caller who
   * may open that lead.
   */
  private List<CrmDtos.ReservedElsewhere> reservedElsewhere(long dealership, Lead lead) {
    if (!lead.isOpen()) {
      return List.of();
    }
    var rows = reservations.elsewhereOf(dealership, List.of(lead.getId()));
    Map<Long, String> holders =
        namesOf(rows.stream().map(r -> r.reservingAssignedUserId()).toList());
    Long scope = visibilityScope();
    java.util.Set<String> seen = new java.util.HashSet<>();
    List<CrmDtos.ReservedElsewhere> out = new java.util.ArrayList<>();
    for (var r : rows) {
      if (out.size() == 5 || !seen.add(r.reservingLeadId() + "/" + r.vrm())) {
        continue;
      }
      boolean openable = scope == null || scope.equals(r.reservingAssignedUserId());
      out.add(
          new CrmDtos.ReservedElsewhere(
              r.vrm(),
              LeadReservationService.money(r.amount()),
              r.reservedAt(),
              openable ? r.reservingPublicId().toString() : null,
              holders.get(r.reservingAssignedUserId()),
              LeadReservationService.heldBy(holders.get(r.reservingAssignedUserId()))));
    }
    return out;
  }

  /**
   * EP-LBC-026 (ADR-134): another registration on an open lead; optionally made primary. It is also
   * a vehicle of interest of the customer, and linked to stock when exactly one vehicle matches.
   */
  @Transactional
  public CrmDtos.LeadDetail addRegistration(
      String publicId, CrmDtos.AddRegistrationRequest request) {
    Lead lead = requireVisibleLead(publicId);
    requireOpen(lead);
    String vrm = LeadCaptureService.normaliseVrm(request.vrm());
    if (vrm == null || !vrm.matches("[A-Z0-9]{2,10}")) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "Enter a registration");
    }
    Instant now = clock.instant();
    long dealership = dealershipId();
    // A lead captured before ADR-134 may have its registration only on the lead row.
    if (lead.getVehicleVrm() != null && lead.getVehicleVrm().matches("[A-Z0-9]{2,10}")) {
      registrations.add(
          dealership, lead.getId(), lead.getVehicleVrm(), "ENQUIRY", null, lead.getCreatedAt());
    }
    boolean added = registrations.add(dealership, lead.getId(), vrm, "STAFF", actorId(), now);
    Customer customer = lead.getCustomer();
    if (customer != null && !interests.existsByCustomerIdAndVrm(customer.getId(), vrm)) {
      interests.save(
          new com.cargem.crm.internal.domain.CustomerVehicleInterest(customer, vrm, false, now));
    }
    if (!lead.isSandbox()) {
      stock
          .findSingleVehicle(dealership, vrm)
          .ifPresent(v -> stock.link(dealership, lead.getId(), v));
    }
    if (added) {
      audit.record(AuditAction.LEAD_REGISTRATION_ADDED, "LEAD", lead.getId(), null, vrm, null);
    }
    if (request.primary() || lead.getVehicleVrm() == null) {
      makePrimaryRegistration(lead, vrm, now);
    }
    return detail(publicId);
  }

  /**
   * EP-LBC-027 (ADR-134): choose which of an open lead's registrations is primary, the one the lead
   * is won with. The source is not chosen: the one the lead came in on stays primary and gets the
   * credit (ADR-135, the client's lead flow of 2026-12-21).
   */
  @Transactional
  public CrmDtos.LeadDetail choosePrimary(String publicId, CrmDtos.ChoosePrimaryRequest request) {
    Lead lead = requireVisibleLead(publicId);
    requireOpen(lead);
    Instant now = clock.instant();
    String vrm = LeadCaptureService.normaliseVrm(request.registration());
    if (vrm == null) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "Choose a registration");
    }
    boolean onLead =
        vrm.equals(lead.getVehicleVrm()) || registrations.has(dealershipId(), lead.getId(), vrm);
    if (!onLead) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "That registration is not on this lead; add it first");
    }
    makePrimaryRegistration(lead, vrm, now);
    return detail(publicId);
  }

  private void makePrimaryRegistration(Lead lead, String vrm, Instant now) {
    String before = lead.getVehicleVrm();
    if (vrm.equals(before)) {
      return;
    }
    lead.choosePrimaryRegistration(vrm, now);
    audit.record(
        AuditAction.LEAD_PRIMARY_CHANGED,
        "LEAD",
        lead.getId(),
        null,
        "registration " + (before == null ? "none" : before) + " -> " + vrm,
        null);
  }

  private static void requireOpen(Lead lead) {
    if (!lead.isOpen()) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "This lead is already closed");
    }
  }

  /** Every enquiry of a customer, newest first: each vehicle they asked about (LEAD-R-27). */
  @Transactional(readOnly = true)
  public List<CrmDtos.EnquiryItem> enquiriesOf(long customerId) {
    List<Lead> rows = leads.findByCustomer(customerId);
    Map<Long, String> names = namesOf(rows.stream().map(Lead::getAssignedUserId).toList());
    Long scope = visibilityScope();
    return rows.stream()
        .map(
            l ->
                new CrmDtos.EnquiryItem(
                    l.getPublicId().toString(),
                    l.getVehicleVrm(),
                    l.getSource().getCode(),
                    l.getStage().getCode(),
                    l.isOpen(),
                    l.getCreatedAt(),
                    names.get(l.getAssignedUserId()),
                    l.getWonAt() != null ? "WON" : l.getLostAt() != null ? "LOST" : null,
                    scope == null || scope.equals(l.getAssignedUserId())))
        .toList();
  }

  /**
   * EP-CUST-007: every hand-off on every lead of a customer, newest first (ADR-116, meeting §9.4).
   * The customer is shared in the dealership (MD-05), so its history is too; ownership of each lead
   * is unchanged by reading it.
   */
  @Transactional(readOnly = true)
  public List<CrmDtos.CustomerAssignmentItem> customerAssignments(long customerId) {
    List<Lead> ofCustomer = leads.findByCustomer(customerId);
    if (ofCustomer.isEmpty()) {
      return List.of();
    }
    Map<Long, Lead> byId = new java.util.HashMap<>();
    ofCustomer.forEach(l -> byId.put(l.getId(), l));
    List<LeadAssignment> rows = assignments.findByLeadIdInOrderByAssignedAtDesc(byId.keySet());
    List<Long> people = new java.util.ArrayList<>();
    rows.forEach(
        a -> {
          people.add(a.getFromUserId());
          people.add(a.getToUserId());
          people.add(a.getActorUserId());
        });
    List<CrmDtos.AssignmentItem> items =
        assignmentItems(rows, namesOf(people), identity.siteNames(dealershipId()));
    List<CrmDtos.CustomerAssignmentItem> result = new java.util.ArrayList<>();
    for (int i = 0; i < rows.size(); i++) {
      Lead lead = byId.get(rows.get(i).getLeadId());
      result.add(
          new CrmDtos.CustomerAssignmentItem(
              lead.getPublicId().toString(), lead.getVehicleVrm(), items.get(i)));
    }
    return result;
  }

  /** The sites of a customer's enquiries, oldest enquiry first (ADR-117). */
  @Transactional(readOnly = true)
  public List<Long> siteIdsOfCustomer(long customerId) {
    List<Long> sites = new java.util.ArrayList<>();
    leads.findByCustomer(customerId).forEach(l -> sites.add(0, l.getSiteId()));
    return sites;
  }

  private String sourceCode(Long sourceId) {
    return sources.findById(sourceId).map(LeadSource::getCode).orElse(null);
  }

  // --- Writes --------------------------------------------------------------

  /**
   * Staff capture of an enquiry (EP-LBC-003). A new lead is assigned to its creator; a repeat of an
   * open lead is attached to it with a source touch and leaves the assignment alone (INT-R-39).
   */
  @Transactional
  public CrmDtos.LeadDetail create(CrmDtos.CreateLeadRequest request) {
    LeadSource source =
        sources
            .findByCodeAndActiveTrue(
                request.sourceCode() == null || request.sourceCode().isBlank()
                    ? "OTHER"
                    : request.sourceCode().trim().toUpperCase(java.util.Locale.ROOT))
            .orElseThrow(
                () -> new DomainException(ErrorCode.VALIDATION_FAILED, "Unknown lead source"));

    Instant now = clock.instant();
    long dealership = dealershipId();
    long actor = actorId();
    LeadCaptureService.Result result =
        capture.capture(
            new LeadCaptureService.Enquiry(
                request.firstName(),
                request.lastName(),
                LeadCaptureService.normaliseEmail(request.email()),
                LeadCaptureService.normalisePhone(request.phone()),
                LeadCaptureService.normaliseVrm(request.vehicleRegistration()),
                source,
                dealership,
                identity.siteForNewRecords(dealership, actor),
                false,
                now,
                actor));
    Lead lead = result.lead();
    fillCustomer(lead.getCustomer(), request.extras());

    if (result.outcome() == LeadCaptureService.Outcome.CREATED) {
      lead.assignTo(actor, now);
      // ADR-116: the first assignment is history too, so the customer's record starts with it.
      assignments.save(
          new LeadAssignment(
              lead.getId(),
              null,
              actor,
              "CREATED",
              "Captured by this staff member",
              actor,
              now,
              rolesText(actor),
              lead.getSiteId()));
      history.save(
          new LeadStageHistory(lead.getId(), null, lead.getStage().getId(), now, actor, "created")
              .in(rolesText(actor), lead.getSiteId()));
      audit.record(AuditAction.LEAD_CREATED, "LEAD", lead.getId(), null, "lead created", null);
    } else {
      audit.record(
          AuditAction.LEAD_CREATED, "LEAD", lead.getId(), null, "repeat enquiry attached", null);
    }
    capture.touch(lead, source, LeadSourceTouch.Channel.STAFF, null, null, actor, now);

    Long scope = visibilityScope();
    if (scope != null && !scope.equals(lead.getAssignedUserId())) {
      // ADR-135: the customer's open lead is a colleague's. The enquiry is on it; the caller is
      // told whose it is and is not given the lead itself.
      Long holder = lead.getAssignedUserId();
      String holderName = holder == null ? null : namesOf(List.of(holder)).get(holder);
      return CrmDtos.LeadDetail.attachedElsewhere(lead.getPublicId().toString(), holderName);
    }
    return detail(lead.getPublicId().toString()).withOutcome(result.outcome().name());
  }

  /**
   * EP-LBC-004. The stage a lead lands in may ask for details (ADR-145): how the customer was
   * contacted, what was paid, or when they are booked in. They are kept with the move, or the lead
   * does not move.
   */
  @Transactional
  public CrmDtos.LeadDetail moveStage(String publicId, CrmDtos.MoveStageRequest request) {
    Lead lead = requireLead(publicId);
    requireVisible(lead);
    if (!lead.isOpen()) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "This lead is already closed");
    }

    PipelineStage target =
        stages
            .findByBoardAndCode(LEAD_BOARD, request.stageCode())
            .filter(PipelineStage::isActive)
            .orElseThrow(() -> new DomainException(ErrorCode.VALIDATION_FAILED, "Unknown stage"));

    PipelineStage from = lead.getStage();
    if (from.getId().equals(target.getId())) {
      // A second press, or a colleague was quicker: nothing more is paid or booked (ADR-145).
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "This lead is already in " + target.getLabel());
    }
    Instant now = clock.instant();
    StageDetailsService.Kept details = stageDetails.keep(lead, target, request, actorId(), now);
    lead.moveTo(target, now);
    // Now, not at commit: the reservation markers in the reply are read from the lead's new stage.
    leads.saveAndFlush(lead);

    history.save(
        new LeadStageHistory(
                lead.getId(), from.getId(), target.getId(), now, actorId(), details.reason())
            .in(rolesText(actorId()), lead.getSiteId())
            .withContact(details.channels(), details.note()));
    Map<String, Object> changes = new java.util.LinkedHashMap<>(details.audit());
    changes.put("from", from.getCode());
    changes.put("to", target.getCode());
    audit.record(
        AuditAction.STATUS_CHANGED,
        "LEAD",
        lead.getId(),
        null,
        from.getCode() + " -> " + target.getCode(),
        changes);

    return detail(lead.getPublicId().toString());
  }

  @Transactional
  public CrmDtos.LeadDetail markLost(String publicId, CrmDtos.MarkLostRequest request) {
    Lead lead = requireLead(publicId);
    requireVisible(lead);
    if (request.reasonCode() == null || request.reasonCode().isBlank()) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "A lost reason is required");
    }
    LostReason reason =
        lostReasons
            .findByCodeAndActiveTrue(request.reasonCode())
            .orElseThrow(
                () -> new DomainException(ErrorCode.VALIDATION_FAILED, "Unknown lost reason"));

    requireOpen(lead);
    Instant now = clock.instant();
    lead.markLost(reason, now, request.note());
    leads.save(lead);
    // ADR-142: nothing is left to follow up on a lost lead.
    activities.closeForLostLead(lead.getDealershipId(), lead.getId(), actorId(), now);
    audit.record(
        AuditAction.STATUS_CHANGED,
        "LEAD",
        lead.getId(),
        null,
        "lost: " + reason.getCode(),
        Map.of("lostFromStage", lead.getStage().getCode(), "reason", reason.getCode()));

    return detail(lead.getPublicId().toString());
  }

  /**
   * EP-LBC-029 (ADR-142): a lead won or lost by mistake is open again. A won lead goes back to the
   * stage it was won from; a lost one never left its stage. The follow-ups that closed with the
   * loss are open again, and a hidden lead is back on the board. Refused while the customer has
   * another open lead, because a customer has one at a time (ADR-135).
   */
  @Transactional
  public CrmDtos.LeadDetail reopen(String publicId) {
    Lead lead = requireLead(publicId);
    requireVisible(lead);
    if (lead.isOpen()) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "This lead is already open");
    }
    if (lead.getCustomer() != null
        && !leads.findOpenByCustomer(lead.getCustomer().getId(), lead.isSandbox()).isEmpty()) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED,
          "This customer already has a newer open lead, so this one cannot be reopened."
              + " Continue on the open lead.");
    }
    Instant now = clock.instant();
    boolean won = lead.getWonAt() != null;
    Instant lostAt = lead.getLostAt();
    PipelineStage from = lead.getStage();
    PipelineStage to = won ? stageBeforeWon(lead) : from;
    lead.reopen(to, now);
    if (lead.isBoardHidden()) {
      lead.setBoardHidden(false, null, now);
    }
    leads.save(lead);
    history.save(
        new LeadStageHistory(
                lead.getId(),
                from.getId(),
                to.getId(),
                now,
                actorId(),
                won ? "Reopened after Won" : "Reopened after Lost")
            .in(rolesText(actorId()), lead.getSiteId()));
    if (!won) {
      activities.reopenAfterLoss(lead.getDealershipId(), lead.getId(), lostAt, now);
    }
    audit.record(
        AuditAction.STATUS_CHANGED,
        "LEAD",
        lead.getId(),
        null,
        (won ? "won" : "lost") + " -> reopened in " + to.getCode(),
        Map.of("from", won ? "WON" : "LOST", "to", to.getCode(), "reopened", true));
    return detail(lead.getPublicId().toString());
  }

  /** EP-LBC-033 (ADR-146): a deposit typed in by hand is put right, with a reason. */
  @Transactional
  public CrmDtos.LeadDetail correctDeposit(
      String publicId, long depositId, CrmDtos.CorrectDepositRequest request) {
    Lead lead = requireVisibleLead(publicId);
    Map<String, Object> changed =
        stageDetails.correctDeposit(lead, depositId, request, actorId(), clock.instant());
    audit.record(AuditAction.LEAD_DEPOSIT_CORRECTED, "LEAD", lead.getId(), null, null, changed);
    return detail(publicId);
  }

  /** EP-LBC-037 (ADR-162): a deposit is taken off the lead, with a reason. */
  @Transactional
  public CrmDtos.LeadDetail removeDeposit(
      String publicId, long depositId, CrmDtos.RemoveDepositRequest request) {
    Lead lead = requireVisibleLead(publicId);
    Map<String, Object> removed =
        stageDetails.removeDeposit(lead, depositId, request, actorId(), clock.instant());
    audit.record(AuditAction.LEAD_DEPOSIT_REMOVED, "LEAD", lead.getId(), null, null, removed);
    return detail(publicId);
  }

  /** The stage a won lead was moved from, or the first stage when that one is no longer used. */
  private PipelineStage stageBeforeWon(Lead lead) {
    List<PipelineStage> working =
        stages.findByBoardAndActiveTrueOrderByPositionAsc(LEAD_BOARD).stream()
            .filter(s -> !s.isTerminal())
            .toList();
    Long before =
        history.findByLeadIdOrderByEnteredAtDesc(lead.getId()).stream()
            .filter(h -> lead.getStage().getId().equals(h.getToStageId()))
            .findFirst()
            .map(LeadStageHistory::getFromStageId)
            .orElse(null);
    return working.stream()
        .filter(s -> s.getId().equals(before))
        .findFirst()
        .orElseGet(() -> working.get(0));
  }

  @Transactional
  public CrmDtos.LeadDetail assign(String publicId, CrmDtos.AssignLeadRequest request) {
    Lead lead = requireLead(publicId);
    // A lead is only ever held by someone in its own dealership (V22). Another dealership's user is
    // refused exactly like an unknown one, so the refusal discloses nothing about them.
    if (request.userId() != null && !identity.isMemberOf(request.userId(), dealershipId())) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "Unknown user");
    }
    Instant now = clock.instant();

    Long previous = lead.getAssignedUserId();
    lead.assignTo(request.userId(), now);
    leads.save(lead);
    long actor = actorId();
    if (request.userId() != null) {
      // Before the hand-off row is written: who held the lead last is read from the earlier ones.
      activities.moveToNewOwner(
          lead.getDealershipId(), lead.getId(), previous, request.userId(), now);
    }
    assignments.save(
        new LeadAssignment(
            lead.getId(),
            previous,
            request.userId(),
            previous == null ? "MANUAL" : "REASSIGN",
            request.reason(),
            actor,
            now,
            rolesText(actor),
            lead.getSiteId()));
    audit.record(
        AuditAction.ROLE_ASSIGNED,
        "LEAD",
        lead.getId(),
        null,
        "lead assigned",
        Map.of("to", String.valueOf(request.userId())));

    return detail(lead.getPublicId().toString());
  }

  /** Assignment rows as the API shows them, with names, role and site (EP-LBC-002, ADR-116). */
  static List<CrmDtos.AssignmentItem> assignmentItems(
      List<LeadAssignment> rows, Map<Long, String> names, Map<Long, String> sites) {
    return rows.stream()
        .map(
            a ->
                new CrmDtos.AssignmentItem(
                    a.getFromUserId(),
                    a.getToUserId(),
                    a.getAssignmentType(),
                    a.getReason(),
                    a.getActorUserId(),
                    a.getAssignedAt(),
                    names.get(a.getFromUserId()),
                    names.get(a.getToUserId()),
                    names.get(a.getActorUserId()),
                    a.getActorRole(),
                    a.getSiteId() == null ? null : sites.get(a.getSiteId())))
        .toList();
  }

  /** The actor's role codes, sorted and comma separated, as recorded on a hand-off (ADR-116). */
  String rolesText(long userId) {
    String text = String.join(",", new java.util.TreeSet<>(identity.rolesOf(userId)));
    return text.isEmpty() ? null : (text.length() > 120 ? text.substring(0, 120) : text);
  }

  /** What each lead is called, by its id; the caller has already checked who may see them. */
  Map<Long, String> leadNames(java.util.Collection<Long> ids) {
    return ids.isEmpty()
        ? Map.of()
        : leads.findWithCustomer(ids).stream()
            .collect(java.util.stream.Collectors.toMap(Lead::getId, Lead::displayName));
  }

  /** ADR-161: the owner of a lead opened from the WhatsApp chat of a closed one. */
  void giveNewLeadTo(Lead lead, Long userId, Instant now) {
    long owner =
        userId == null || !identity.isMemberOf(userId, dealershipId()) ? actorId() : userId;
    lead.assignTo(owner, now);
    assignments.save(
        new LeadAssignment(
            lead.getId(),
            null,
            owner,
            "CREATED",
            "From the WhatsApp chat of an earlier lead",
            actorId(),
            now,
            rolesText(actorId()),
            lead.getSiteId()));
  }

  /** EP-LBC-008: a manager or controller hides a lead from the board and list, or shows it. */
  @Transactional
  public CrmDtos.LeadDetail setBoardVisibility(String publicId, boolean hidden) {
    Lead lead = requireLead(publicId);
    changeBoardVisibility(lead, hidden);
    return detail(lead.getPublicId().toString());
  }

  /**
   * EP-LBC-030 (ADR-142): the same for several leads at once, all or none. Returns how many
   * changed; a lead already as asked is left alone.
   */
  @Transactional
  public CrmDtos.BoardVisibilityResult setBoardVisibility(
      java.util.Collection<UUID> publicIds, boolean hidden) {
    java.util.Set<UUID> wanted = new java.util.HashSet<>(publicIds);
    List<Lead> found = leads.findByPublicIdIn(wanted);
    if (found.size() != wanted.size()) {
      throw new DomainException(ErrorCode.NOT_FOUND, "Lead not found");
    }
    int changed = 0;
    for (Lead lead : found) {
      changed += changeBoardVisibility(lead, hidden) ? 1 : 0;
    }
    return new CrmDtos.BoardVisibilityResult(changed);
  }

  private boolean changeBoardVisibility(Lead lead, boolean hidden) {
    if (lead.isBoardHidden() == hidden) {
      return false;
    }
    lead.setBoardHidden(hidden, actorId(), clock.instant());
    leads.save(lead);
    audit.record(
        AuditAction.LEAD_BOARD_VISIBILITY_CHANGED,
        "LEAD",
        lead.getId(),
        null,
        hidden ? "hidden from board" : "shown on board",
        Map.of("hidden", hidden));
    return true;
  }

  /** The lead, if it exists in the dealership and the caller may see it; otherwise 404. */
  Lead requireVisibleLead(String publicId) {
    Lead lead = requireLead(publicId);
    requireVisible(lead);
    return lead;
  }

  /** Display names for user ids, within the caller's dealership. */
  Map<Long, String> displayNames(java.util.Collection<Long> userIds) {
    return namesOf(userIds);
  }

  // --- Helpers -------------------------------------------------------------

  /** EP-LBC-007: stages, lost reasons and, for a user who may assign, the possible assignees. */
  @Transactional(readOnly = true)
  public CrmDtos.LeadOptions options() {
    List<CrmDtos.Option> stageOptions =
        stages.findByBoardAndActiveTrueOrderByPositionAsc(LEAD_BOARD).stream()
            .map(s -> new CrmDtos.Option(s.getCode(), s.getLabel()))
            .toList();
    List<CrmDtos.Option> reasons =
        lostReasons.findByActiveTrueOrderByLabelAsc().stream()
            .map(r -> new CrmDtos.Option(r.getCode(), r.getLabel()))
            .toList();
    boolean mayAssign =
        identity
            .currentUser()
            .map(u -> u.permissions().contains(com.cargem.identity.api.Permissions.CRM_ASSIGN_LEAD))
            .orElse(false);
    List<CrmDtos.Assignee> assignees =
        mayAssign
            ? identity
                .staffWithPermission(
                    dealershipId(), com.cargem.identity.api.Permissions.CRM_VIEW_LEAD)
                .stream()
                .map(m -> new CrmDtos.Assignee(m.id(), m.name()))
                .toList()
            : null;
    List<CrmDtos.Option> sourceOptions =
        sources.findByActiveTrueOrderByLabelAsc().stream()
            .map(s -> new CrmDtos.Option(s.getCode(), s.getLabel()))
            .toList();
    return new CrmDtos.LeadOptions(stageOptions, reasons, assignees, sourceOptions);
  }

  private Map<Long, String> namesOf(java.util.Collection<Long> userIds) {
    List<Long> ids = userIds.stream().filter(java.util.Objects::nonNull).distinct().toList();
    // A HashMap, because an unassigned lead looks up a null id; immutable maps throw on that.
    return ids.isEmpty()
        ? new java.util.HashMap<>()
        : new java.util.HashMap<>(identity.displayNames(ids, dealershipId()));
  }

  /** ADR-136: the reservation markers of the cards on one board. */
  private record Markers(
      Map<Long, CrmDtos.ReservationItem> own,
      Map<Long, List<CrmDtos.ReservedElsewhere>> elsewhere,
      Map<Long, LeadTemperatureService.Reading> temperatures) {
    static final Markers NONE = new Markers(Map.of(), Map.of(), Map.of());
  }

  private CrmDtos.LeadCard card(
      Lead lead,
      Instant now,
      Map<Long, String> names,
      Map<Long, String> sites,
      Map<Long, Instant> nextDue,
      Markers markers) {
    PipelineStage stage = lead.getStage();
    LeadTemperatureService.Reading temperature = markers.temperatures().get(lead.getId());
    return new CrmDtos.LeadCard(
        lead.getPublicId().toString(),
        lead.displayName(),
        lead.getCustomer() == null ? null : lead.getCustomer().getPhone(),
        lead.getSource().getCode(),
        stage.getCode(),
        stage.getLabel(),
        stage.getPosition(),
        lead.getAssignedUserId(),
        temperature == null ? null : temperature.level().name(),
        StageAgeing.daysBetween(lead.getEnteredStageAt(), now),
        StageAgeing.daysRemaining(lead.getEnteredStageAt(), stage.getMaxDays(), now),
        ageing(lead, now),
        names.get(lead.getAssignedUserId()),
        lead.isOpen(),
        lead.isBoardHidden(),
        lead.getCreatedAt(),
        lead.getVehicleVrm(),
        lead.getSiteId() == null ? null : sites.get(lead.getSiteId()),
        nextDue.get(lead.getId()),
        lead.getCustomer() == null ? null : lead.getCustomer().getPublicId().toString(),
        markers.own().get(lead.getId()),
        markers.elsewhere().getOrDefault(lead.getId(), List.of()).isEmpty()
            ? null
            : markers.elsewhere().get(lead.getId()),
        StageAgeing.hoursBetween(lead.getEnteredStageAt(), now),
        StageAgeing.hoursRemaining(lead.getEnteredStageAt(), stage.getTargetHours(), now),
        temperature == null ? null : temperature.info());
  }

  private String ageing(Lead lead, Instant now) {
    PipelineStage stage = lead.getStage();
    if (stage.getTargetHours() != null) {
      // ADR-143: a target in clock hours replaces the day limit.
      return StageAgeing.stateInHours(
              lead.getEnteredStageAt(), stage.getTargetHours(), stage.getWarningHours(), now)
          .name();
    }
    return StageAgeing.state(
            lead.getEnteredStageAt(),
            lead.getStage().getMaxDays(),
            lead.getStage().getWarningDays(),
            now)
        .name();
  }

  private String stageCode(Long stageId) {
    return stageId == null
        ? null
        : stages.findById(stageId).map(PipelineStage::getCode).orElse(null);
  }

  /** EP-LBC-020: the lead, if the caller may see it, it is open and it has no customer yet. */
  @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
  public Lead leadWithoutCustomer(String publicId) {
    Lead lead = requireLead(publicId);
    requireVisible(lead);
    if (lead.getCustomer() != null) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "This lead already has a customer");
    }
    if (!lead.isOpen()) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "This lead is closed");
    }
    return lead;
  }

  /** The customers an email or phone already belongs to (LEAD-R-11 matching). */
  public java.util.Set<Long> customersMatching(String email, String phone) {
    return capture.matchIds(email, phone);
  }

  /** EP-LBC-020: link the customer and record it on the lead's history. */
  @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
  public CrmDtos.LeadDetail linkCustomer(Lead lead, Customer customer, boolean existing) {
    lead.attachCustomer(customer, clock.instant());
    leads.save(lead);
    audit.record(
        AuditAction.CUSTOMER_UPDATED,
        "LEAD",
        lead.getId(),
        null,
        existing ? "existing customer linked to the lead" : "customer added to the lead",
        Map.of("customerMatch", existing ? "MATCHED" : "CREATED"));
    return detail(lead.getPublicId().toString());
  }

  /**
   * The extra details of a staff enquiry fill only what the customer record does not hold yet
   * (client 17 Dec); a recorded detail is changed only through EP-CUST-003. The audit row names the
   * fields, never their values.
   */
  private void fillCustomer(Customer customer, CrmDtos.CustomerExtras x) {
    if (customer == null || x == null) {
      return;
    }
    List<String> filled = new java.util.ArrayList<>();
    fill(filled, "title", customer.getTitle(), x.title(), customer::setTitle);
    fill(filled, "middleName", customer.getMiddleName(), x.middleName(), customer::setMiddleName);
    fill(
        filled,
        "companyName",
        customer.getCompanyName(),
        x.companyName(),
        customer::setCompanyName);
    fill(filled, "telephone", customer.getTelephone(), x.telephone(), customer::setTelephone);
    fill(
        filled,
        "addressLine1",
        customer.getAddressLine1(),
        x.addressLine1(),
        customer::setAddressLine1);
    fill(
        filled,
        "addressLine2",
        customer.getAddressLine2(),
        x.addressLine2(),
        customer::setAddressLine2);
    fill(filled, "city", customer.getCity(), x.city(), customer::setCity);
    fill(filled, "county", customer.getCounty(), x.county(), customer::setCounty);
    fill(filled, "postcode", customer.getPostcode(), x.postcode(), customer::setPostcode);
    if (!filled.isEmpty()) {
      customers.save(customer);
      audit.record(
          AuditAction.CUSTOMER_UPDATED,
          "CUSTOMER",
          customer.getId(),
          null,
          "details added with an enquiry",
          Map.of("fields", String.join(",", filled)));
    }
  }

  private static void fill(
      List<String> filled,
      String name,
      String current,
      String given,
      java.util.function.Consumer<String> set) {
    if ((current == null || current.isBlank()) && given != null && !given.isBlank()) {
      set.accept(given.trim());
      filled.add(name);
    }
  }

  private Lead requireLead(String publicId) {
    UUID id;
    try {
      id = UUID.fromString(publicId);
    } catch (IllegalArgumentException e) {
      throw new DomainException(ErrorCode.NOT_FOUND, "Lead not found");
    }
    return leads
        .findByPublicId(id)
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Lead not found"));
  }

  /** A salesperson sees only their own leads; anyone who may assign sees the board. */
  private void requireVisible(Lead lead) {
    if (canSeeAll()) {
      return;
    }
    Long actor = actorId();
    if (lead.getAssignedUserId() == null || !lead.getAssignedUserId().equals(actor)) {
      // Deliberately 404, not 403: existence is not disclosed to someone outside the scope.
      throw new DomainException(ErrorCode.NOT_FOUND, "Lead not found");
    }
  }

  /** How far back the "assigned to you" notice looks (EP-LBC-024). */
  static final java.time.Duration ASSIGNED_LOOKBACK = java.time.Duration.ofHours(48);

  /**
   * EP-LBC-024: leads handed to the caller by someone else after {@code since} (at most 48 hours
   * back, newest first, at most 20), which the caller still holds and are still open. A lead the
   * caller assigned to themselves, or created, is not news to them and is left out.
   */
  @Transactional(readOnly = true)
  public List<CrmDtos.AssignedToMe> assignedToMe(Instant since) {
    Instant floor = clock.instant().minus(ASSIGNED_LOOKBACK);
    Instant from = since == null || since.isBefore(floor) ? floor : since;
    long me = actorId();
    List<LeadAssignment> rows =
        assignments.findTop20ByToUserIdAndAssignedAtAfterOrderByAssignedAtDesc(me, from).stream()
            .filter(a -> a.getActorUserId() == null || a.getActorUserId() != me)
            .toList();
    if (rows.isEmpty()) {
      return List.of();
    }
    Map<Long, Lead> byId =
        leads.findAllById(rows.stream().map(LeadAssignment::getLeadId).distinct().toList()).stream()
            .collect(Collectors.toMap(Lead::getId, l -> l));
    Map<Long, String> names = namesOf(rows.stream().map(LeadAssignment::getActorUserId).toList());
    return rows.stream()
        .filter(
            a -> {
              Lead l = byId.get(a.getLeadId());
              return l != null
                  && l.isOpen()
                  && l.getAssignedUserId() != null
                  && l.getAssignedUserId() == me;
            })
        .map(
            a -> {
              Lead l = byId.get(a.getLeadId());
              return new CrmDtos.AssignedToMe(
                  a.getId(),
                  l.getPublicId().toString(),
                  l.displayName(),
                  l.getVehicleVrm(),
                  a.getAssignmentType(),
                  a.getAssignedAt(),
                  a.getActorUserId() == null ? null : names.get(a.getActorUserId()));
            })
        .toList();
  }

  /** Null when the caller sees every lead; otherwise the caller, who sees only their own. */
  Long visibilityScope() {
    return canSeeAll() ? null : actorId();
  }

  long currentDealershipId() {
    return dealershipId();
  }

  private boolean canSeeAll() {
    return holds(com.cargem.identity.api.Permissions.CRM_ASSIGN_LEAD);
  }

  private boolean holds(String permission) {
    return identity.currentUser().map(u -> u.permissions().contains(permission)).orElse(false);
  }

  private long dealershipId() {
    return identity
        .currentUser()
        .map(IdentityPort.CurrentUser::dealershipId)
        .orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED));
  }

  private long actorId() {
    return identity
        .currentUser()
        .map(IdentityPort.CurrentUser::id)
        .orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED));
  }
}
