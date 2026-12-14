package com.cargem.crm.internal.service;

import com.cargem.crm.internal.domain.ApiClient;
import com.cargem.crm.internal.domain.ApiClientKey;
import com.cargem.crm.internal.repo.ApiClientKeyRepository;
import com.cargem.crm.internal.repo.ApiClientRepository;
import com.cargem.platform.api.tenancy.DealershipScoped;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * API-key authentication for the third-party intake API (ADR-092).
 *
 * <p>Only a SHA-256 hash is stored. A key is shown once, at issue, and never retrievable. The
 * plaintext never reaches a log, an audit row or an error response.
 */
@Service
public class ApiKeyService {

  private static final SecureRandom RANDOM = new SecureRandom();
  private static final String LIVE_PREFIX = "cgk_live_";
  private static final String TEST_PREFIX = "cgk_test_";

  private final ApiClientKeyRepository keys;
  private final ApiClientRepository clients;
  private final Clock clock;
  private final JdbcTemplate jdbc;

  public ApiKeyService(
      ApiClientKeyRepository keys, ApiClientRepository clients, Clock clock, JdbcTemplate jdbc) {
    this.keys = keys;
    this.clients = clients;
    this.clock = clock;
    this.jdbc = jdbc;
  }

  /**
   * Resolves a key to its client and the client's dealership.
   *
   * <p>Explicit SQL, because this runs before any dealership is in scope: it is how the request's
   * dealership is found (V22, ADR-096). A key works only while it is unrevoked, its client active
   * and the client's dealership active.
   */
  @Transactional
  public Optional<AuthenticatedClient> authenticate(String rawKey) {
    if (rawKey == null || rawKey.isBlank()) {
      return Optional.empty();
    }
    Optional<AuthenticatedClient> client =
        jdbc
            .query(
                """
                SELECT k.id, c.id, c.public_id, c.name, c.sandbox, c.scopes, c.dealership_id
                FROM api_client_keys k
                  JOIN api_clients c ON c.id = k.client_id
                  JOIN dealerships d ON d.id = c.dealership_id
                WHERE k.key_hash = ? AND k.revoked_at IS NULL AND c.active AND d.active
                """,
                (rs, i) ->
                    new KeyMatch(
                        rs.getLong(1),
                        new AuthenticatedClient(
                            rs.getLong(2),
                            rs.getObject(3, UUID.class),
                            rs.getString(4),
                            rs.getBoolean(5),
                            scopes(rs.getString(6)),
                            rs.getLong(7))),
                sha256(rawKey))
            .stream()
            .findFirst()
            .map(
                match -> {
                  jdbc.update(
                      "UPDATE api_client_keys SET last_used_at = ? WHERE id = ?",
                      java.sql.Timestamp.from(clock.instant()),
                      match.keyId());
                  return match.client();
                });
    return client;
  }

  private record KeyMatch(long keyId, AuthenticatedClient client) {}

  private static Set<String> scopes(String csv) {
    return Arrays.stream(csv.split(","))
        .map(String::trim)
        .filter(s -> !s.isEmpty())
        .collect(Collectors.toUnmodifiableSet());
  }

  /** Issue a key. Returns the plaintext exactly once; only the hash is persisted. */
  @Transactional
  public IssuedKey issue(long clientId, String label) {
    ApiClient client =
        clients
            .findById(clientId)
            .orElseThrow(() -> new IllegalArgumentException("Unknown API client: " + clientId));
    String raw = (client.isSandbox() ? TEST_PREFIX : LIVE_PREFIX) + randomToken();
    ApiClientKey key =
        new ApiClientKey(client, raw.substring(0, 12), sha256(raw), label, clock.instant());
    keys.save(key);
    return new IssuedKey(raw, key.getKeyPrefix());
  }

  public static String sha256(String value) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException ex) {
      throw new IllegalStateException("SHA-256 is unavailable", ex);
    }
  }

  private static String randomToken() {
    byte[] bytes = new byte[32];
    RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  public record IssuedKey(String plaintext, String prefix) {}

  /**
   * The partner client a request acts for. It acts inside its own dealership only, which is what
   * scopes every query the request makes (V22).
   */
  public record AuthenticatedClient(
      long id, UUID publicId, String name, boolean sandbox, Set<String> scopes, long dealershipId)
      implements DealershipScoped {}
}
