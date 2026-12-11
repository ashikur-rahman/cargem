package com.cargem.crm.internal.service;

import com.cargem.crm.internal.domain.ApiClient;
import com.cargem.crm.internal.domain.ApiClientKey;
import com.cargem.crm.internal.repo.ApiClientKeyRepository;
import com.cargem.crm.internal.repo.ApiClientRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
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

  public ApiKeyService(ApiClientKeyRepository keys, ApiClientRepository clients, Clock clock) {
    this.keys = keys;
    this.clients = clients;
    this.clock = clock;
  }

  @Transactional
  public Optional<AuthenticatedClient> authenticate(String rawKey) {
    if (rawKey == null || rawKey.isBlank()) {
      return Optional.empty();
    }
    return keys.findByKeyHashAndRevokedAtIsNull(sha256(rawKey))
        .filter(key -> key.getClient().isActive())
        .map(
            key -> {
              key.touch(clock.instant());
              ApiClient client = key.getClient();
              return new AuthenticatedClient(
                  client.getId(),
                  client.getPublicId(),
                  client.getName(),
                  client.isSandbox(),
                  client.scopeSet());
            });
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

  public record AuthenticatedClient(
      long id, UUID publicId, String name, boolean sandbox, Set<String> scopes) {}
}
