package com.cargem.integration.internal.service;

import com.cargem.crm.api.LeadCapturePort;
import com.cargem.integration.api.EmailIntakeDtos;
import com.cargem.integration.internal.domain.IngestionItem;
import com.cargem.integration.internal.domain.IntegrationConnector;
import com.cargem.integration.internal.email.LeadEmailParsers;
import com.cargem.integration.internal.email.MailMessage;
import com.cargem.integration.internal.email.MimeReader;
import com.cargem.integration.internal.repo.IngestionItemRepository;
import com.cargem.integration.internal.repo.IntegrationConnectorRepository;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The email ingestion pipeline (EP-MAIL): store the original, read it, recognise its source and
 * format, and either hand it to CRM lead capture or leave it for review. Nothing is discarded and
 * nothing is force-parsed (INT-R-20/34/42). Re-delivering a message changes nothing (INT-R-25).
 *
 * <p>Two connectors feed it the same bytes (INT-R-42/43): the manual upload, kept under its first
 * name "mock mailbox" (INT-R-40), and the Microsoft 365 reader ({@code MailboxReader}, ADR-102).
 */
@Service
public class EmailIngestionService {

  private static final Logger log = LoggerFactory.getLogger(EmailIngestionService.class);

  static final String MOCK_CONNECTOR = "MAIL_MOCK";
  static final int MAX_BYTES = 2 * 1024 * 1024;
  static final int PAGE_SIZE = 30;

  private final IntegrationConnectorRepository connectors;
  private final IngestionItemRepository items;
  private final LeadCapturePort leads;
  private final ObjectMapper json;
  private final Clock clock;
  private final boolean mockEnabled;
  private final com.cargem.audit.api.AuditPort audit;

  public EmailIngestionService(
      IntegrationConnectorRepository connectors,
      IngestionItemRepository items,
      LeadCapturePort leads,
      ObjectMapper json,
      Clock clock,
      @Value("${cargem.integration.mail-mock.enabled:false}") boolean mockEnabled,
      com.cargem.audit.api.AuditPort audit) {
    this.audit = audit;
    this.connectors = connectors;
    this.items = items;
    this.leads = leads;
    this.json = json;
    this.clock = clock;
    this.mockEnabled = mockEnabled;
  }

  /**
   * EP-MAIL-002: one .eml through the mock connector. Not found unless enabled for this deployment.
   */
  @Transactional
  public EmailIntakeDtos.IngestionItemView ingestMock(EmailIntakeDtos.MockEmailRequest request) {
    if (!mockEnabled) {
      throw new DomainException(ErrorCode.NOT_FOUND, "The mock mailbox is not enabled");
    }
    byte[] raw;
    try {
      raw = Base64.getMimeDecoder().decode(request.contentBase64());
    } catch (IllegalArgumentException ex) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "contentBase64 is not base64");
    }
    if (raw.length == 0 || raw.length > MAX_BYTES) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "The message must be 1 byte to 2 MB");
    }
    return ingest(connector(), raw, request.fileName());
  }

  /**
   * One message read from a live mailbox (ADR-102): stored and processed exactly as an upload is,
   * under that mailbox's connector, created on first use.
   */
  @Transactional
  public EmailIntakeDtos.IngestionItemView ingestFromMailbox(
      String connectorCode, String provider, byte[] raw) {
    return ingest(connectorFor(connectorCode, provider, "ACTIVE"), raw, null);
  }

  /**
   * A message too large to store whole is still recorded, as FAILED, so it is visible and nothing
   * is silently dropped (INT-R-33); its content stays in the mailbox.
   */
  @Transactional
  public void recordTooLarge(String connectorCode, String provider, String externalRef) {
    IntegrationConnector connector = connectorFor(connectorCode, provider, "ACTIVE");
    String ref = truncate(externalRef, 255);
    if (items.findByConnectorIdAndExternalRef(connector.getId(), ref).isPresent()) {
      return;
    }
    Instant now = clock.instant();
    Map<String, Object> p = new LinkedHashMap<>();
    p.put("tooLarge", true);
    p.put("messageId", externalRef);
    p.put("mimeBase64", "");
    IngestionItem item;
    try {
      item = items.save(new IngestionItem(connector.getId(), ref, json.writeValueAsString(p), now));
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("payload could not be serialised", ex);
    }
    item.fail("TOO_LARGE");
  }

  /**
   * A message that was fetched but could not be stored or processed (for example a control
   * character the database rejects) is still recorded, as FAILED, so it is visible and the mailbox
   * reader can move past it instead of retrying it forever (code review finding 4). The raw bytes
   * are kept so it can be read again, and its content stays in the mailbox.
   */
  @Transactional
  public void recordUnprocessable(
      String connectorCode, String provider, String externalRef, byte[] raw) {
    IntegrationConnector connector = connectorFor(connectorCode, provider, "ACTIVE");
    String ref = truncate(externalRef, 255);
    if (items.findByConnectorIdAndExternalRef(connector.getId(), ref).isPresent()) {
      return;
    }
    Instant now = clock.instant();
    Map<String, Object> p = new LinkedHashMap<>();
    p.put("messageId", externalRef);
    p.put("mimeBase64", raw == null ? "" : Base64.getEncoder().encodeToString(raw));
    IngestionItem item;
    try {
      item = items.save(new IngestionItem(connector.getId(), ref, json.writeValueAsString(p), now));
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("payload could not be serialised", ex);
    }
    item.fail("COULD_NOT_PROCESS");
  }

  /**
   * Whether any connector of this dealership already holds the message, so the mailbox reader
   * neither downloads it again nor makes a second lead from a message also uploaded by hand.
   */
  @Transactional(readOnly = true)
  public boolean alreadyReceived(String externalRef) {
    return externalRef != null && items.existsByExternalRef(truncate(externalRef.trim(), 255));
  }

  /**
   * EP-MAIL-001, by {@code category}: {@code FINANCE} is the Finance emails tab (ADR-113), {@code
   * REVIEW} what still waits for a reviewer and {@code LEAD} everything else (INT-R-51); without
   * one, every email but finance. {@code today} keeps only what arrived since midnight, London
   * time.
   */
  @Transactional(readOnly = true)
  public EmailIntakeDtos.IngestionList list(
      String state, int page, String category, boolean today) {
    boolean finance = "FINANCE".equalsIgnoreCase(category);
    boolean leadTab = "LEAD".equalsIgnoreCase(category);
    if ("REVIEW".equalsIgnoreCase(category)) {
      state = IngestionItem.State.NEEDS_REVIEW.name();
    }
    PageRequest request = PageRequest.of(Math.max(0, page), PAGE_SIZE);
    Instant since =
        today
            ? java.time.LocalDate.now(clock.withZone(java.time.ZoneId.of("Europe/London")))
                .atStartOfDay(java.time.ZoneId.of("Europe/London"))
                .toInstant()
            : Instant.EPOCH;
    // Without a state the list is the worklist and history, never what was deleted (ADR-109).
    List<String> leftOut =
        leadTab
            ? List.of(IngestionItem.State.IGNORED.name(), IngestionItem.State.NEEDS_REVIEW.name())
            : List.of(IngestionItem.State.IGNORED.name());
    org.springframework.data.domain.Page<IngestionItem> found =
        state == null || state.isBlank()
            ? items
                .findPageByChannelAndStateNotInAndFinanceAndReceivedAtGreaterThanEqualOrderByReceivedAtDescIdDesc(
                    IngestionItem.CHANNEL_EMAIL, leftOut, finance, since, request)
            : items
                .findPageByChannelAndStateAndFinanceAndReceivedAtGreaterThanEqualOrderByReceivedAtDescIdDesc(
                    IngestionItem.CHANNEL_EMAIL,
                    state.trim().toUpperCase(Locale.ROOT),
                    finance,
                    since,
                    request);
    return new EmailIntakeDtos.IngestionList(
        mockEnabled,
        found.getContent().stream().map(this::listView).toList(),
        found.getTotalElements(),
        request.getPageNumber(),
        PAGE_SIZE);
  }

  /** EP-MAIL-007: delete an email after review; it stays stored, out of the worklist (ADR-109). */
  @Transactional
  public EmailIntakeDtos.IngestionItemView dismiss(long id) {
    IngestionItem item = find(id);
    if (IngestionItem.State.IMPORTED.name().equals(item.getState())) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "This email has already become a lead");
    }
    item.dismiss();
    // The item id only: never a sender, subject or address (AGENTS §6.5).
    audit.record(
        com.cargem.audit.api.AuditAction.EMAIL_ITEM_DISMISSED,
        "EMAIL_INGESTION",
        item.getId(),
        null,
        "deleted after review",
        Map.of());
    return listView(item);
  }

  /** EP-MAIL-008: a reviewer makes a lead from an email the reader could not (ADR-109). */
  @Transactional
  public EmailIntakeDtos.IngestionItemView addLead(long id, EmailIntakeDtos.AddLeadRequest body) {
    IngestionItem item = find(id);
    if (IngestionItem.State.IMPORTED.name().equals(item.getState())) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "This email has already become a lead");
    }
    String first = blankToNull(body.firstName());
    String email = blankToNull(body.email());
    String phone = blankToNull(body.phone());
    if (first == null && blankToNull(body.lastName()) == null && email == null && phone == null) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "Give at least a name, an email address or a phone number");
    }
    String source = body.sourceCode().trim().toUpperCase(Locale.ROOT);
    MailMessage mail = null;
    try {
      mail = MimeReader.read(stored(item).raw());
    } catch (MimeReader.UnreadableMessage ex) {
      // a lead with the reviewer's values and no message text
    }
    Instant now = clock.instant();
    LeadCapturePort.Captured captured =
        leads.captureEmail(
            new LeadCapturePort.EmailEnquiry(
                first,
                blankToNull(body.lastName()),
                email,
                phone,
                blankToNull(body.vehicleRegistration()),
                source,
                mail == null ? null : mail.subject(),
                mail == null ? null : LeadEmailParsers.readableText(mail),
                item.getId(),
                mail == null || mail.sentAt() == null ? now : mail.sentAt(),
                false,
                null));
    if (!source.equals(captured.leadSourceCode())) {
      // The capture fell back to another source: refuse, and the transaction undoes the lead.
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "Unknown lead source");
    }
    if (mail != null) {
      recordReservation(mail, captured, blankToNull(body.vehicleRegistration()), item.getId());
    }
    item.imported(
        "MANUAL",
        null,
        captured.leadId(),
        UUID.fromString(captured.leadPublicId()),
        captured.outcome(),
        captured.leadSourceCode(),
        captured.customerMatch());
    log.info(
        "Email ingestion item {}: added as lead {} by a reviewer",
        item.getId(),
        captured.leadPublicId());
    return listView(item);
  }

  private static String blankToNull(String value) {
    return value == null || value.isBlank() ? null : value.trim();
  }

  /** EP-MAIL-003: one item in full, re-read from the stored original. */
  @Transactional(readOnly = true)
  public EmailIntakeDtos.IngestionDetail detail(long id) {
    IngestionItem item = find(id);
    Stored stored = stored(item);
    MailMessage mail = null;
    try {
      mail = MimeReader.read(stored.raw());
    } catch (MimeReader.UnreadableMessage ex) {
      // shown as received, with nothing extracted
    }
    boolean forwarded = mail != null && LeadEmailParsers.looksForwarded(mail);
    MailMessage original = forwarded ? LeadEmailParsers.unwrapForward(mail) : null;
    EmailIntakeDtos.Extracted extracted = null;
    LeadEmailParsers.ParsedEnquiry e = mail == null ? null : LeadEmailParsers.suggest(mail);
    if (e != null) {
      extracted =
          new EmailIntakeDtos.Extracted(
              e.firstName(), e.lastName(), e.email(), e.phone(), e.vrm(), e.businessRef());
    }
    return new EmailIntakeDtos.IngestionDetail(
        view(item, false),
        stored.fileName(),
        mail == null ? null : mail.fromAddress(),
        mail == null ? null : mail.subject(),
        mail == null ? null : mail.sentAt(),
        forwarded,
        original == null ? null : original.fromAddress(),
        extracted,
        mail == null ? null : LeadEmailParsers.readableText(mail),
        item.getAttempts(),
        known(item, e));
  }

  /**
   * For an email without a lead: the customers its address or phone already belong to (ADR-111).
   */
  private List<EmailIntakeDtos.KnownCustomer> known(
      IngestionItem item, LeadEmailParsers.ParsedEnquiry e) {
    if (e == null || IngestionItem.State.IMPORTED.name().equals(item.getState())) {
      return List.of();
    }
    return leads.customersMatching(e.email(), e.phone()).stream()
        .map(k -> new EmailIntakeDtos.KnownCustomer(k.publicId(), k.name()))
        .toList();
  }

  /**
   * EP-MAIL-004: run an item without a lead through the pipeline again, from the stored original
   * (INT-R-35, §6). An imported item is left alone: its lead exists.
   */
  @Transactional
  public EmailIntakeDtos.IngestionItemView retry(long id) {
    IngestionItem item = find(id);
    if (IngestionItem.State.IMPORTED.name().equals(item.getState())) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "This email has already become a lead");
    }
    IntegrationConnector connector =
        connectors
            .findById(item.getConnectorId())
            .orElseThrow(() -> new IllegalStateException("connector missing"));
    item.retried();
    return process(item, connector, stored(item).raw(), clock.instant(), false);
  }

  private EmailIntakeDtos.IngestionItemView ingest(
      IntegrationConnector connector, byte[] raw, String fileName) {
    Instant now = clock.instant();
    MailMessage mail = null;
    String externalRef;
    try {
      mail = MimeReader.read(raw);
      externalRef =
          mail.messageId() != null && !mail.messageId().isBlank()
              ? truncate(mail.messageId().trim(), 255)
              : "sha256:" + sha256(raw);
    } catch (MimeReader.UnreadableMessage ex) {
      externalRef = "sha256:" + sha256(raw);
    }

    var existing = items.findByConnectorIdAndExternalRef(connector.getId(), externalRef);
    if (existing.isEmpty()) {
      // Already received through the other connector (read from the mailbox, or uploaded by hand):
      // report that item rather than make a second lead from the same message (INT-R-25).
      var elsewhere = items.findFirstByExternalRefOrderByIdAsc(externalRef);
      if (elsewhere.isPresent()) {
        return view(elsewhere.get(), true);
      }
    }
    if (existing.isPresent()) {
      IngestionItem item = existing.get();
      if (IngestionItem.State.IMPORTED.name().equals(item.getState())) {
        return view(item, true);
      }
      // The same message again, still without a lead: try once more, from the stored original,
      // in case the parsers have improved since (INT-R-25 still holds: at most one lead).
      item.retried();
      return process(item, connector, stored(item).raw(), now, true);
    }

    IngestionItem fresh =
        new IngestionItem(connector.getId(), externalRef, payload(raw, mail, fileName), now);
    fresh.markFinance(mail != null && IngestionItem.financeSender(mail.fromAddress()));
    IngestionItem item = items.save(fresh);
    return process(item, connector, raw, now, false);
  }

  private EmailIntakeDtos.IngestionItemView process(
      IngestionItem item, IntegrationConnector connector, byte[] raw, Instant now, boolean replay) {
    MailMessage mail;
    try {
      mail = MimeReader.read(raw);
    } catch (MimeReader.UnreadableMessage ex) {
      item.fail("UNREADABLE");
      connector.attempted(false, now);
      log.info("Email ingestion item {}: unreadable", item.getId());
      return view(item, replay);
    }

    LeadEmailParsers.Result result = LeadEmailParsers.parse(mail);
    if (result instanceof LeadEmailParsers.Review review) {
      item.review(review.reason(), review.parserSource(), review.formatKey());
      connector.attempted(true, now);
      log.info("Email ingestion item {}: needs review ({})", item.getId(), review.reason());
      return view(item, replay);
    }

    LeadEmailParsers.ParsedEnquiry e = ((LeadEmailParsers.Parsed) result).enquiry();
    LeadCapturePort.Captured captured =
        leads.captureEmail(
            new LeadCapturePort.EmailEnquiry(
                e.firstName(),
                e.lastName(),
                e.email(),
                e.phone(),
                e.vrm(),
                e.leadSourceCode(),
                mail.subject(),
                e.message(),
                item.getId(),
                mail.sentAt() == null ? now : mail.sentAt(),
                true,
                e.postcode()));
    if ("HELD".equals(captured.outcome())) {
      // ADR-135: the email or phone belongs to more than one customer, so the enquiry cannot be put
      // on one of them: a reviewer adds it as a lead or deletes it. A single known customer is
      // never held: the enquiry goes onto their open lead, or opens a new one on their profile.
      item.review("SEVERAL_CUSTOMERS", e.parserSource(), e.formatKey());
      connector.attempted(true, now);
      log.info("Email ingestion item {}: held, matches several customers", item.getId());
      return view(item, replay);
    }
    recordReservation(mail, captured, e.vrm(), item.getId());
    item.imported(
        e.parserSource(),
        e.formatKey(),
        captured.leadId(),
        UUID.fromString(captured.leadPublicId()),
        captured.outcome(),
        captured.leadSourceCode(),
        captured.customerMatch());
    connector.attempted(true, now);
    // Identifiers and outcomes only: never the body or contact details (INT-R-39, AGENTS §6.7).
    log.info(
        "Email ingestion item {}: {} {} -> lead {} {}",
        item.getId(),
        e.parserSource(),
        e.formatKey(),
        captured.leadPublicId(),
        captured.outcome());
    return view(item, replay);
  }

  /**
   * ADR-136: a reservation email's amount and date go onto the lead the email landed on, which then
   * moves forward to Reserved / Deposit. Any other email changes nothing here.
   */
  private void recordReservation(
      MailMessage mail, LeadCapturePort.Captured captured, String vrm, long itemId) {
    LeadEmailParsers.Reservation r = LeadEmailParsers.reservation(mail);
    if (r == null || captured.leadId() == null) {
      return;
    }
    leads.recordReservation(
        captured.leadId(),
        vrm,
        new LeadCapturePort.Reservation(
            r.amount(), r.reservedAt() != null ? r.reservedAt() : mail.sentAt()),
        itemId);
  }

  /**
   * ADR-136 backfill (approved by the user 2026-12-21 14:07): an email received before reservation
   * emails were read has its reservation recorded now, by the same path as a new one; the lead
   * moves forward to Reserved / Deposit unless a person moved it after the email arrived. Once per
   * email; an email that is not a reservation, or has no lead, changes nothing. True when recorded
   * now.
   */
  @Transactional
  public boolean applyEarlierReservation(long id) {
    IngestionItem item = find(id);
    if (!IngestionItem.State.IMPORTED.name().equals(item.getState()) || item.getLeadId() == null) {
      return false;
    }
    MailMessage mail;
    try {
      mail = MimeReader.read(stored(item).raw());
    } catch (MimeReader.UnreadableMessage ex) {
      return false;
    }
    LeadEmailParsers.Reservation r = LeadEmailParsers.reservation(mail);
    if (r == null) {
      return false;
    }
    String vrm =
        LeadEmailParsers.parse(mail) instanceof LeadEmailParsers.Parsed parsed
            ? parsed.enquiry().vrm()
            : null;
    return leads.recordEarlierReservation(
        item.getLeadId(),
        vrm,
        new LeadCapturePort.Reservation(
            r.amount(), r.reservedAt() != null ? r.reservedAt() : mail.sentAt()),
        item.getId(),
        item.getReceivedAt());
  }

  /**
   * INT-R-50 clean-up (approved by the user 2026-12-28 11:13): the message this email left on its
   * lead before boilerplate was removed gets its cleaned text, worked out from the stored original,
   * which is not changed. Returns how many messages changed; running it again changes nothing.
   */
  @Transactional
  public int cleanSavedText(long id) {
    IngestionItem item = find(id);
    if (!IngestionItem.State.IMPORTED.name().equals(item.getState()) || item.getLeadId() == null) {
      return 0;
    }
    MailMessage mail;
    try {
      mail = MimeReader.read(stored(item).raw());
    } catch (MimeReader.UnreadableMessage ex) {
      return 0;
    }
    int changed = 0;
    for (Map.Entry<String, String> text : LeadEmailParsers.earlierTexts(mail).entrySet()) {
      changed += leads.replaceEmailText(item.getLeadId(), text.getKey(), text.getValue());
    }
    return changed;
  }

  private IngestionItem find(long id) {
    // A provider record of the lead API gateway is not an email (ADR-132, D1).
    return items
        .findById(id)
        .filter(i -> IngestionItem.CHANNEL_EMAIL.equals(i.getChannel()))
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "No such email"));
  }

  private record Stored(byte[] raw, String fileName) {}

  private Stored stored(IngestionItem item) {
    try {
      var node = json.readTree(item.getRawPayload());
      return new Stored(
          Base64.getDecoder().decode(node.path("mimeBase64").asText()),
          node.hasNonNull("fileName") ? node.get("fileName").asText() : null);
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("stored payload unreadable", ex);
    }
  }

  private IntegrationConnector connector() {
    return connectorFor(MOCK_CONNECTOR, "MOCK", "MOCK");
  }

  private IntegrationConnector connectorFor(String code, String provider, String status) {
    return connectors
        .findByCode(code)
        .orElseGet(
            () ->
                connectors.save(
                    new IntegrationConnector(code, provider, "EMAIL", status, clock.instant())));
  }

  /** The original, kept whole for audit and replay (INT-R-21, INT-R-29). */
  private String payload(byte[] raw, MailMessage mail, String fileName) {
    Map<String, Object> p = new LinkedHashMap<>();
    p.put("fileName", fileName);
    if (mail != null) {
      p.put("messageId", mail.messageId());
      p.put("from", mail.fromAddress());
      p.put("subject", mail.subject());
      p.put("sentAt", mail.sentAt() == null ? null : mail.sentAt().toString());
    }
    p.put("mimeBase64", Base64.getEncoder().encodeToString(raw));
    try {
      return json.writeValueAsString(p);
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("payload could not be serialised", ex);
    }
  }

  /** A list row: the item and, from the stored original's header copy, sender and subject. */
  private EmailIntakeDtos.IngestionItemView listView(IngestionItem i) {
    EmailIntakeDtos.IngestionItemView base = view(i, false);
    String sender = null;
    String subject = null;
    try {
      var node = json.readTree(i.getRawPayload());
      sender = node.hasNonNull("from") ? node.get("from").asText() : null;
      subject = node.hasNonNull("subject") ? node.get("subject").asText() : null;
    } catch (JsonProcessingException ex) {
      // shown without them
    }
    return new EmailIntakeDtos.IngestionItemView(
        base.id(),
        base.state(),
        base.reason(),
        base.parserSource(),
        base.formatKey(),
        base.leadSourceCode(),
        base.leadPublicId(),
        base.leadOutcome(),
        base.customerMatch(),
        base.receivedAt(),
        false,
        sender,
        subject,
        base.clearedBySystem());
  }

  private static EmailIntakeDtos.IngestionItemView view(IngestionItem i, boolean replayed) {
    return new EmailIntakeDtos.IngestionItemView(
        i.getId(),
        i.getState(),
        i.getFailureDetail(),
        i.getParserSource(),
        i.getFormatKey(),
        i.getLeadSourceCode(),
        i.getLeadPublicId() == null ? null : i.getLeadPublicId().toString(),
        i.getLeadOutcome(),
        i.getCustomerMatch(),
        i.getReceivedAt(),
        replayed,
        null,
        null,
        i.isClearedBySystem());
  }

  private static String sha256(byte[] raw) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw));
    } catch (NoSuchAlgorithmException ex) {
      throw new IllegalStateException(ex);
    }
  }

  private static String truncate(String value, int max) {
    return value.length() <= max ? value : value.substring(0, max);
  }
}
