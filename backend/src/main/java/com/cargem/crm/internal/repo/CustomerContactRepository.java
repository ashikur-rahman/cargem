package com.cargem.crm.internal.repo;

import com.cargem.crm.internal.domain.CustomerContact;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Extra phones and emails; queries are dealership-scoped by Hibernate's tenant filter. */
public interface CustomerContactRepository extends JpaRepository<CustomerContact, Long> {

  List<CustomerContact> findByCustomerIdOrderByIdAsc(long customerId);

  Optional<CustomerContact> findByIdAndCustomerId(long id, long customerId);

  /**
   * Customers holding any of these values of one kind as an extra contact (matching, duplicates).
   */
  @Query(
      "select distinct c.customerId from CustomerContact c, Customer cu"
          + " where cu.id = c.customerId and cu.deletedAt is null"
          + " and c.kind = :kind and c.value in :values")
  List<Long> findCustomerIds(
      @Param("kind") String kind, @Param("values") Collection<String> values);
}
