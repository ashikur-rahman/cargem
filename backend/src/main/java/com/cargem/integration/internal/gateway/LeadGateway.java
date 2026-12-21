package com.cargem.integration.internal.gateway;

import com.cargem.crm.api.LeadCapturePort;
import com.cargem.integration.internal.domain.IngestionItem;
import com.cargem.integration.internal.domain.IntegrationConnector;
import com.cargem.integration.internal.repo.IngestionItemRepository;
import com.cargem.integration.internal.repo.IntegrationConnectorRepository;
import com.cargem.platform.api.tenancy.DealershipScoped;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The lead API gateway core (ADR-132). For each {@link LeadProvider} it fetches what changed, keeps
 * every version of every record as received in {@code integration_ingestion} (channel {@code API}),
 * and hands a new record to CRM's one capture rule. A later version of a record already on a lead
 * is noted on that lead and never moves it (D2).
 *
 * <ul>
 *   <li>Idempotent: a record's version is stored once ({@code key@version}); a repeated fetch
 *       changes nothing.
 *   <li>Each record is its own transaction. Provider calls happen outside any transaction.
 *   <li>Rate limits, server errors and outages back off exponentially with jitter, per connector;
 *       "Poll now" still runs.
 *   <li>Acts for one dealership through a connector principal, never as a user.
 *   <li>Logs counts only: never a customer's details, a key or a token.
 * </ul>
 */
@Service
public class LeadGateway {

  static final String CHANNEL_API = IngestionItem.CHANNEL_API;
  private static final Duration FIRST_BACKOFF = Duration.ofMinutes(5);
  private static final Duration MAX_BACKOFF = Duration.ofHours(1);

  private static final Logger log = LoggerFactory.getLogger(LeadGateway.class);

  /** The gateway acting for its dealership; holds no user, no authority and no secret. */
  record GatewayPrincipal(long dealershipId, String connector) implements DealershipScoped {
    @Override
    public String toString() {
      return "connector " + connector;
    }
  }

  /** What one fetch did. */
  public record PollResult(
      boolean ran, int listed, int added, int alreadyHeld, int failed, String error) {}

  private final List<LeadProvider> providers;
  private final IntegrationConnectorRepository connectors;
  private final IngestionItemRepository items;
  private final LeadCapturePort capture;
  private final JdbcTemplate jdbc;
  private final TransactionTemplate tx;
  private final ObjectMapper json;
  private final Clock clock;
  private final Map<String, AtomicBoolean> running = new ConcurrentHashMap<>();

  public LeadGateway(
      List<LeadProvider> providers,
      IntegrationConnectorRepository connectors,
      IngestionItemRepository items,
      LeadCapturePort capture,
      JdbcTemplate jdbc,
      TransactionTemplate tx,
      ObjectMapper json,
      Clock clock) {
    this.providers = List.copyOf(providers);
    this.connectors = connectors;
    this.items = items;
    this.capture = capture;
    this.jdbc = jdbc;
    this.tx = tx;
    this.json = json;
    this.clock = clock;
  }

  public List<LeadProvider> providers() {
    return providers;
  }

  public Optional<LeadProvider> provider(String code) {
    return providers.stream().filter(p -> p.code().equalsIgnoreCase(code)).findFirst();
  }

  /** The dealership a provider acts for, when it is configured and that dealership exists. */
  public Optional<Long> dealershipId(LeadProvider provider) {
    if (!provider.configured()) {
      return Optional.empty();
    }
    List<Long> ids =
        jdbc.queryForList(
            "SELECT id FROM dealerships WHERE active AND code = ?",
            Long.class,
            provider.dealershipCode());
    return ids.size() == 1 ? Optional.of(ids.get(0)) : Optional.empty();
  }

  /**
   * Every minute: each scheduled provider whose interval has passed and that is not backing off.
   */
  @Scheduled(
      initialDelayString = "${cargem.integration.gateway.initial-delay:PT1M}",
      fixedDelayString = "${cargem.integration.gateway.tick:PT1M}")
  public void scheduledTick() {
    for (LeadProvider provider : providers) {
      if (provider.configured() && provider.scheduledPolling()) {
        try {
          if (due(provider)) {
            poll(provider, false);
          }
        } catch (RuntimeException ex) {
          // The class only: a database message can quote row values, and those are customer data.
          log.error(
              "Lead gateway: scheduled fetch for {} failed ({})",
              provider.code(),
              ex.getClass().getSimpleName());
        }
      }
    }
  }

  private boolean due(LeadProvider provider) {
    Optional<Long> dealership = dealershipId(provider);
    if (dealership.isEmpty()) {
      return false;
    }
    return asConnector(
        dealership.get(),
        provider.code(),
        () ->
            tx.execute(
                s -> {
                  Optional<IntegrationConnector> found = connectors.findByCode(provider.code());
                  if (found.isEmpty()) {
                    return true;
                  }
                  Instant now = clock.instant();
                  IntegrationConnector c = found.get();
                  Instant backoff = backoffUntil(c);
                  if (backoff != null && now.isBefore(backoff)) {
                    return false;
                  }
                  return c.getLastAttemptedAt() == null
                      || !now.isBefore(c.getLastAttemptedAt().plus(provider.pollInterval()));
                }));
  }

  /** One fetch now, from the schedule or from "Poll now" ({@code manual}). */
  public PollResult poll(LeadProvider provider, boolean manual) {
    Optional<Long> dealership = dealershipId(provider);
    if (dealership.isEmpty()) {
      return new PollResult(false, 0, 0, 0, 0, "The provider is not configured");
    }
    AtomicBoolean flag = running.computeIfAbsent(provider.code(), k -> new AtomicBoolean());
    if (!flag.compareAndSet(false, true)) {
      return new PollResult(false, 0, 0, 0, 0, "A fetch is already running");
    }
    try {
      return asConnector(dealership.get(), provider.code(), () -> run(provider, dealership.get()));
    } finally {
      flag.set(false);
    }
  }

  private <T> T asConnector(long dealershipId, String code, java.util.function.Supplier<T> work) {
    SecurityContext previous = SecurityContextHolder.getContext();
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(
        new UsernamePasswordAuthenticationToken(
            new GatewayPrincipal(dealershipId, code), null, List.of()));
    SecurityContextHolder.setContext(context);
    try {
      return work.get();
    } finally {
      SecurityContextHolder.setContext(previous);
    }
  }

  private PollResult run(LeadProvider provider, long dealershipId) {
    Instant started = clock.instant();
    long connectorId = tx.execute(s -> connector(provider).getId());
    int listed = 0;
    int added = 0;
    int held = 0;
    int failed = 0;
    String error = null;
    boolean retryLater = false;
    try {
      List<LeadProvider.Listed> found = provider.list();
      listed = found.size();
      for (LeadProvider.Listed record : found) {
        String ref = ref(record.key(), record.version());
        if (Boolean.TRUE.equals(
            tx.execute(s -> items.existsByConnectorIdAndExternalRef(connectorId, ref)))) {
          held++;
          continue;
        }
        LeadProvider.ProviderRecord full = provider.read(record);
        if (store(provider, connectorId, dealershipId, full)) {
          added++;
        } else {
          failed++;
        }
      }
    } catch (LeadProvider.ProviderException ex) {
      error = ex.getMessage();
      retryLater = ex.retryLater();
    } catch (RuntimeException ex) {
      log.error(
          "Lead gateway: {} fetch stopped ({})", provider.code(), ex.getClass().getSimpleName());
      error = "A record could not be stored; it will be tried again at the next fetch";
      retryLater = true;
    }
    String result = error;
    boolean backOff = retryLater;
    int l = listed;
    int a = added;
    int h = held;
    int f = failed;
    tx.executeWithoutResult(
        s -> {
          IntegrationConnector c = connector(provider);
          c.checked(result == null, result, config(c, backOff, l, a, h, f, started), started);
          connectors.save(c);
        });
    // Counts only (ADR-132): never a name, an address, a key or a token.
    log.info(
        "Lead gateway: {} listed {}, added {}, already held {}, failed {}{}",
        provider.code(),
        listed,
        added,
        held,
        failed,
        error == null ? "" : "; stopped: " + error);
    return new PollResult(true, listed, added, held, failed, error);
  }

  /**
   * Stores one version of a record and captures or notes it, in one transaction. If capture fails
   * the version is stored as FAILED in a second transaction so the fetch can go on.
   */
  private boolean store(
      LeadProvider provider,
      long connectorId,
      long dealershipId,
      LeadProvider.ProviderRecord record) {
    String ref = ref(record.key(), record.version());
    try {
      tx.executeWithoutResult(s -> apply(provider, connectorId, dealershipId, record, ref));
      return true;
    } catch (RuntimeException ex) {
      log.warn(
          "Lead gateway: {} record could not become a lead ({})",
          provider.code(),
          ex.getClass().getSimpleName());
      tx.executeWithoutResult(
          s -> {
            IngestionItem item =
                IngestionItem.fromProvider(
                    connectorId, ref, wrap(provider, record), provider.sandbox(), clock.instant());
            item.fail("CAPTURE_FAILED");
            items.save(item);
          });
      return false;
    }
  }

  private void apply(
      LeadProvider provider,
      long connectorId,
      long dealershipId,
      LeadProvider.ProviderRecord record,
      String ref) {
    Instant now = clock.instant();
    String prefix = record.key() + "@";
    Optional<IngestionItem> base =
        items.findFirstByConnectorIdAndExternalRefStartingWithAndLeadIdIsNotNullOrderByIdAsc(
            connectorId, prefix);
    Optional<IngestionItem> previous =
        items.findFirstByConnectorIdAndExternalRefStartingWithOrderByIdDesc(connectorId, prefix);
    IngestionItem item =
        items.save(
            IngestionItem.fromProvider(
                connectorId, ref, wrap(provider, record), provider.sandbox(), now));
    if (base.isPresent()) {
      // A later version of a record already on a lead: noted, never acted on (D2).
      String note =
          provider.describeChange(
              payload(previous.orElse(base.get()).getRawPayload()), record.rawJson());
      capture.noteProviderUpdate(base.get().getLeadId(), note);
      item.imported(
          provider.provider(),
          "UPDATE",
          base.get().getLeadId(),
          base.get().getLeadPublicId(),
          "UPDATED",
          base.get().getLeadSourceCode(),
          base.get().getCustomerMatch());
      return;
    }
    NormalisedEnquiry e = record.enquiry();
    if (e == null || !e.identifiable()) {
      item.review("NO_CONTACT", provider.provider(), "RECORD");
      return;
    }
    LeadCapturePort.Captured captured =
        capture.captureApi(
            new LeadCapturePort.ApiEnquiry(
                e.firstName(),
                e.lastName(),
                e.email(),
                e.phone(),
                e.vehicleRegistration(),
                e.postcode(),
                e.sourceCode(),
                e.subject(),
                e.message(),
                item.getId(),
                now,
                provider.sandbox(),
                site(dealershipId, e.siteCode())));
    item.imported(
        provider.provider(),
        "RECORD",
        captured.leadId(),
        java.util.UUID.fromString(captured.leadPublicId()),
        captured.outcome(),
        captured.leadSourceCode(),
        captured.customerMatch());
  }

  /** A site of this dealership by code, when the provider account is mapped to one. */
  private Long site(long dealershipId, String code) {
    if (code == null || code.isBlank()) {
      return null;
    }
    List<Long> ids =
        jdbc.queryForList(
            "SELECT id FROM sites WHERE dealership_id = ? AND active AND upper(code) = upper(?)",
            Long.class,
            dealershipId,
            code.trim());
    return ids.size() == 1 ? ids.get(0) : null;
  }

  static String ref(String key, String version) {
    String ref = key + "@" + (version == null ? "0" : version);
    return ref.length() <= 255 ? ref : ref.substring(0, 255);
  }

  /** The stored envelope: which provider, which version, and the record exactly as received. */
  private String wrap(LeadProvider provider, LeadProvider.ProviderRecord record) {
    ObjectNode envelope = json.createObjectNode();
    envelope.put("provider", provider.provider());
    envelope.put("environment", provider.environment());
    envelope.put("key", record.key());
    envelope.put("version", record.version());
    try {
      envelope.set("payload", json.readTree(record.rawJson()));
    } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
      envelope.put("payloadText", record.rawJson());
    }
    return envelope.toString();
  }

  private String payload(String envelope) {
    JsonNode node = read(envelope).path("payload");
    return node.isMissingNode() ? "{}" : node.toString();
  }

  IntegrationConnector connector(LeadProvider provider) {
    IntegrationConnector c =
        connectors
            .findByCode(provider.code())
            .orElseGet(
                () ->
                    connectors.save(
                        new IntegrationConnector(
                            provider.code(),
                            provider.provider(),
                            "API",
                            "ACTIVE",
                            clock.instant())));
    c.describe("ACTIVE", provider.credentialRef(), clock.instant());
    return c;
  }

  private String config(
      IntegrationConnector c,
      boolean backOff,
      int listed,
      int added,
      int held,
      int failed,
      Instant at) {
    ObjectNode config = (ObjectNode) read(c.getConfig());
    ObjectNode last = config.putObject("lastCheck");
    last.put("at", at.toString());
    last.put("listed", listed);
    last.put("added", added);
    last.put("alreadyHeld", held);
    last.put("failed", failed);
    if (backOff) {
      int failures = config.path("failures").asInt(0) + 1;
      long minutes =
          Math.min(MAX_BACKOFF.toMinutes(), FIRST_BACKOFF.toMinutes() << Math.min(failures - 1, 6));
      long jitter = ThreadLocalRandom.current().nextLong(0, 31);
      config.put("failures", failures);
      config.put(
          "backoffUntil", at.plus(Duration.ofMinutes(minutes)).plusSeconds(jitter).toString());
    } else {
      config.remove("failures");
      config.remove("backoffUntil");
    }
    return config.toString();
  }

  Instant backoffUntil(IntegrationConnector c) {
    JsonNode node = read(c.getConfig()).path("backoffUntil");
    return node.isTextual() ? Instant.parse(node.asText()) : null;
  }

  JsonNode lastCheck(IntegrationConnector c) {
    return read(c.getConfig()).path("lastCheck");
  }

  private JsonNode read(String text) {
    try {
      JsonNode node = json.readTree(text == null ? "{}" : text);
      return node.isObject() ? node : json.createObjectNode();
    } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
      return json.createObjectNode();
    }
  }
}
