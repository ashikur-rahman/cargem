package com.cargem.integration.internal.gateway;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.util.List;

/**
 * One lead provider behind the lead API gateway (ADR-132). An adapter authenticates, fetches and
 * maps; the gateway ({@link LeadGateway}) owns the raw archive, idempotency, sandbox, connector
 * status, back-off and capture into CRM. A new provider is one implementation of this, one
 * connector code and its secrets in environment variables.
 */
public interface LeadProvider {

  /** The connector code, unique per dealership, e.g. {@code AUTOTRADER_DEALS}. */
  String code();

  /** The provider, e.g. {@code AUTOTRADER}. */
  String provider();

  /** {@code PULL} (the gateway asks) or {@code PUSH} (the provider sends). */
  String mode();

  /** {@code sandbox} or {@code production}; a sandbox record always makes a sandbox lead. */
  String environment();

  default boolean sandbox() {
    return !"production".equals(environment());
  }

  /** Names of unset environment variables, never their values. Empty when configured. */
  List<String> missingSettings();

  default boolean configured() {
    return missingSettings().isEmpty();
  }

  /** Whether the gateway fetches on a schedule, as well as on "Poll now". */
  boolean scheduledPolling();

  Duration pollInterval();

  /** The dealership the provider account belongs to, by code. */
  String dealershipCode();

  /** Where the secret lives, by name only, e.g. {@code env:AUTOTRADER_API_SECRET}. */
  String credentialRef();

  /** Records changed within the provider's look-back window. */
  List<Listed> list() throws ProviderException;

  /** Completes one listed record (vehicle, messages) and normalises it. */
  ProviderRecord read(Listed listed) throws ProviderException;

  /**
   * What changed between two stored versions of a record, as one line for the lead's history
   * (ADR-132 D2), or null when nothing a salesperson needs changed.
   */
  String describeChange(String previousRaw, String currentRaw);

  /** One record as listed: its stable key and its version (e.g. a last-updated time). */
  record Listed(String key, String version, JsonNode body) {}

  /** One record ready to store: the raw JSON kept as received and what it says. */
  record ProviderRecord(String key, String version, String rawJson, NormalisedEnquiry enquiry) {}

  /**
   * A failure talking to the provider. The message is shown to administrators, so it names the HTTP
   * status or the problem and never carries a response body, a key or a token.
   */
  class ProviderException extends Exception {
    private final boolean retryLater;

    public ProviderException(String message, boolean retryLater) {
      super(message);
      this.retryLater = retryLater;
    }

    /** Rate limited, a server error or unreachable: back off, then try again. */
    public boolean retryLater() {
      return retryLater;
    }
  }
}
