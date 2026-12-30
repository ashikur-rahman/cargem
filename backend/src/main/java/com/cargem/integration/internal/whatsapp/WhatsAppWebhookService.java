package com.cargem.integration.internal.whatsapp;

import com.cargem.identity.api.IdentityPort;
import com.cargem.integration.api.WhatsAppDtos;
import com.cargem.integration.internal.domain.IntegrationConnector;
import com.cargem.integration.internal.domain.WhatsAppWebhookEvent;
import com.cargem.integration.internal.repo.IntegrationConnectorRepository;
import com.cargem.integration.internal.repo.WhatsAppWebhookEventRepository;
import com.cargem.platform.api.tenancy.DealershipScoped;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The WhatsApp webhook (ADR-160): Meta's address check, and saving what Meta sends.
 *
 * <ul>
 *   <li>Nothing is read or saved before the signature over the raw body is proven.
 *   <li>A call is saved and answered at once; handling it comes afterwards, from the saved row.
 *   <li>With receiving off or not set up it answers "not now", so Meta keeps the messages and tries
 *       again for up to seven days.
 *   <li>Acts for one dealership through a connector principal, never as a user.
 *   <li>Logs outcomes only: never a body, a phone number, the secret or the token.
 * </ul>
 */
@Service
public class WhatsAppWebhookService {

  static final String CONNECTOR = "WHATSAPP";
  private static final String ACCOUNT_OBJECT = "whatsapp_business_account";

  private static final Logger log = LoggerFactory.getLogger(WhatsAppWebhookService.class);

  /** What became of one call from Meta. */
  public enum Outcome {
    SAVED,
    ALREADY_HELD,
    NOT_WHATSAPP,
    NOT_RECEIVING,
    BAD_SIGNATURE,
    UNREADABLE
  }

  /** The webhook acting for its dealership; holds no user, no authority and no secret. */
  record WhatsAppPrincipal(long dealershipId) implements DealershipScoped {
    @Override
    public String toString() {
      return "connector " + CONNECTOR;
    }
  }

  private final WhatsAppSettings settings;
  private final WhatsAppWebhookEventRepository events;
  private final IntegrationConnectorRepository connectors;
  private final IdentityPort identity;
  private final JdbcTemplate jdbc;
  private final TransactionTemplate tx;
  private final ObjectMapper json;
  private final Clock clock;

  /** Since this server started; enough to see a wrong app secret, and nothing to fill a table. */
  private final AtomicLong refused = new AtomicLong();

  private volatile Instant lastRefusedAt;

  public WhatsAppWebhookService(
      WhatsAppSettings settings,
      WhatsAppWebhookEventRepository events,
      IntegrationConnectorRepository connectors,
      IdentityPort identity,
      JdbcTemplate jdbc,
      TransactionTemplate tx,
      ObjectMapper json,
      Clock clock) {
    this.settings = settings;
    this.events = events;
    this.connectors = connectors;
    this.identity = identity;
    this.jdbc = jdbc;
    this.tx = tx;
    this.json = json;
    this.clock = clock;
  }

  /** Meta's "Verify and save": true when the token is ours. Works with receiving still off. */
  public boolean verify(String mode, String token) {
    byte[] ours = settings.verifyToken();
    boolean ok =
        "subscribe".equals(mode)
            && token != null
            && ours.length > 0
            && MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8), ours);
    if (!ok) {
      log.warn("WhatsApp webhook: an address check with a wrong or missing token was refused");
      return false;
    }
    dealershipId()
        .ifPresent(
            id ->
                asConnector(
                    id,
                    () ->
                        tx.executeWithoutResult(
                            s -> {
                              IntegrationConnector c =
                                  connectors
                                      .findByCode(CONNECTOR)
                                      .orElseGet(
                                          () ->
                                              new IntegrationConnector(
                                                  CONNECTOR,
                                                  "META",
                                                  "WEBHOOK",
                                                  "ACTIVE",
                                                  clock.instant()));
                              c.attempted(true, clock.instant());
                              connectors.save(c);
                            })));
    log.info("WhatsApp webhook: Meta checked the address");
    return true;
  }

  /** One signed call from Meta. */
  public Outcome receive(byte[] body, String signature) {
    Optional<Long> dealership = dealershipId();
    if (!settings.receiving() || !settings.configured() || dealership.isEmpty()) {
      return Outcome.NOT_RECEIVING;
    }
    if (!WhatsAppSignature.matches(body, signature, settings.appSecret())) {
      refused.incrementAndGet();
      lastRefusedAt = clock.instant();
      log.warn("WhatsApp webhook: a call without Meta's signature was refused");
      return Outcome.BAD_SIGNATURE;
    }
    JsonNode root;
    try {
      root = json.readTree(body);
    } catch (java.io.IOException ex) {
      log.warn("WhatsApp webhook: a signed call could not be read as JSON");
      return Outcome.UNREADABLE;
    }
    if (root == null || !ACCOUNT_OBJECT.equals(root.path("object").asText())) {
      log.info("WhatsApp webhook: a signed call about something other than WhatsApp was left");
      return Outcome.NOT_WHATSAPP;
    }
    String state =
        forOurNumber(root) ? WhatsAppWebhookEvent.RECEIVED : WhatsAppWebhookEvent.UNKNOWN_NUMBER;
    long id = dealership.get();
    Integer added =
        asConnector(
            id,
            () ->
                tx.execute(
                    s ->
                        events.add(
                            id,
                            new String(body, StandardCharsets.UTF_8),
                            sha256(body),
                            state,
                            clock.instant())));
    boolean saved = added != null && added == 1;
    log.info("WhatsApp webhook: {} ({})", saved ? "saved" : "already held", state);
    return saved ? Outcome.SAVED : Outcome.ALREADY_HELD;
  }

  /** EP-WA-001: the connection, for the caller's dealership only. */
  @Transactional(readOnly = true)
  public WhatsAppDtos.WhatsAppStatus status(String callbackPath) {
    Optional<Long> mine = identity.currentUser().map(IdentityPort.CurrentUser::dealershipId);
    if (mine.isEmpty() || !mine.equals(dealershipId())) {
      return new WhatsAppDtos.WhatsAppStatus(
          false, false, false, List.of(), null, null, null, null, 0, 0, 0, null);
    }
    return new WhatsAppDtos.WhatsAppStatus(
        true,
        settings.configured(),
        settings.receiving(),
        settings.missingSettings(),
        settings.phoneNumberId().isEmpty() ? null : settings.phoneNumberId(),
        callbackPath,
        connectors
            .findByCode(CONNECTOR)
            .map(IntegrationConnector::getLastSuccessfulAt)
            .orElse(null),
        events
            .findFirstByOrderByReceivedAtDescIdDesc()
            .map(WhatsAppWebhookEvent::getReceivedAt)
            .orElse(null),
        events.count(),
        events.countByState(WhatsAppWebhookEvent.UNKNOWN_NUMBER),
        refused.get(),
        lastRefusedAt);
  }

  /**
   * False when the call names WhatsApp numbers and none of them is ours. One that names no number
   * is about the account itself.
   */
  private boolean forOurNumber(JsonNode root) {
    boolean named = false;
    for (JsonNode entry : root.path("entry")) {
      for (JsonNode change : entry.path("changes")) {
        String number =
            change.path("value").path("metadata").path("phone_number_id").asText("").trim();
        if (number.equals(settings.phoneNumberId())) {
          return true;
        }
        named |= !number.isEmpty();
      }
    }
    return !named;
  }

  private Optional<Long> dealershipId() {
    List<Long> ids =
        jdbc.queryForList(
            "SELECT id FROM dealerships WHERE active AND code = ?",
            Long.class,
            settings.dealershipCode());
    return ids.size() == 1 ? Optional.of(ids.get(0)) : Optional.empty();
  }

  private void asConnector(long dealershipId, Runnable work) {
    asConnector(
        dealershipId,
        () -> {
          work.run();
          return null;
        });
  }

  private <T> T asConnector(long dealershipId, java.util.function.Supplier<T> work) {
    SecurityContext previous = SecurityContextHolder.getContext();
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(
        new UsernamePasswordAuthenticationToken(
            new WhatsAppPrincipal(dealershipId), null, List.of()));
    SecurityContextHolder.setContext(context);
    try {
      return work.get();
    } finally {
      SecurityContextHolder.setContext(previous);
    }
  }

  private static String sha256(byte[] body) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body));
    } catch (NoSuchAlgorithmException ex) {
      throw new IllegalStateException("SHA-256 is not available", ex);
    }
  }
}
