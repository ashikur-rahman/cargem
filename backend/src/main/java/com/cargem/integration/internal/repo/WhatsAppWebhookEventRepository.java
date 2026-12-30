package com.cargem.integration.internal.repo;

import com.cargem.integration.internal.domain.WhatsAppWebhookEvent;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WhatsAppWebhookEventRepository extends JpaRepository<WhatsAppWebhookEvent, Long> {

  /** Saves one call; 0 when the same body is already held, also when both arrive at once. */
  @Modifying
  @Query(
      value =
          "INSERT INTO whatsapp_webhook_events (dealership_id, body, body_hash, state, received_at)"
              + " VALUES (:dealershipId, :body, :hash, :state, :now)"
              + " ON CONFLICT (dealership_id, body_hash) DO NOTHING",
      nativeQuery = true)
  int add(
      @Param("dealershipId") long dealershipId,
      @Param("body") String body,
      @Param("hash") String hash,
      @Param("state") String state,
      @Param("now") Instant now);

  long countByState(String state);

  Optional<WhatsAppWebhookEvent> findFirstByOrderByReceivedAtDescIdDesc();
}
