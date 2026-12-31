package com.cargem.crm.api;

import java.time.Instant;
import java.util.Collection;

/** The calls from Meta, which the integration module keeps as they came (ADR-160). */
public interface WhatsAppKeptCalls {

  /**
   * Takes messages, by Meta's ids of them, out of the kept calls, in the caller's transaction
   * (ADR-170). What a call says about anybody else stays. {@code since}: when the first of them was
   * written.
   */
  void forget(
      long dealershipId,
      WhatsAppGateway.Recipient person,
      Collection<String> messageIds,
      Instant since);
}
