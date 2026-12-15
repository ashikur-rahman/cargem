package com.cargem.crm.internal.repo;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

/**
 * The one place CRM reads stock, and the one place it writes {@code lead_vehicles} (INT-R-48).
 *
 * <p>There is no inventory module in code yet, so there is no {@code inventory.api} to call. This
 * reads {@code vehicles} by registration only, scoped explicitly to the dealership (native SQL
 * bypasses the Hibernate tenant filter, so the scope is a parameter, never omitted). When the
 * inventory module is built, this class is replaced by a call to its API; nothing else in CRM
 * touches {@code vehicles}.
 */
@Repository
public class StockMatchRepository {

  @PersistenceContext private EntityManager em;

  /**
   * The vehicle with this registration, only when exactly one live vehicle of the dealership has
   * it. Spaces and case are ignored on both sides.
   */
  public Optional<Long> findSingleVehicle(long dealershipId, String vrm) {
    @SuppressWarnings("unchecked")
    List<Number> ids =
        em.createNativeQuery(
                """
                SELECT v.id FROM vehicles v
                WHERE v.dealership_id = :dealership
                  AND v.deleted_at IS NULL
                  AND upper(regexp_replace(v.registration_number, '[^A-Za-z0-9]', '', 'g')) = :vrm
                LIMIT 2
                """)
            .setParameter("dealership", dealershipId)
            .setParameter("vrm", vrm)
            .getResultList();
    return ids.size() == 1 ? Optional.of(ids.get(0).longValue()) : Optional.empty();
  }

  /** Links a lead to a confirmed stock vehicle. Idempotent. */
  public void link(long dealershipId, long leadId, long vehicleId) {
    em.createNativeQuery(
            """
            INSERT INTO lead_vehicles (dealership_id, lead_id, vehicle_id)
            VALUES (:dealership, :lead, :vehicle)
            ON CONFLICT (lead_id, vehicle_id) DO NOTHING
            """)
        .setParameter("dealership", dealershipId)
        .setParameter("lead", leadId)
        .setParameter("vehicle", vehicleId)
        .executeUpdate();
  }

  public boolean isLinked(long leadId) {
    Number count =
        (Number)
            em.createNativeQuery("SELECT count(*) FROM lead_vehicles WHERE lead_id = :lead")
                .setParameter("lead", leadId)
                .getSingleResult();
    return count.longValue() > 0;
  }
}
