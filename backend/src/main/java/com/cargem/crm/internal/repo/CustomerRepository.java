package com.cargem.crm.internal.repo;

import com.cargem.crm.internal.domain.Customer;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

  Optional<Customer> findByPublicIdAndDeletedAtIsNull(UUID publicId);

  /** Email is CITEXT, so this comparison is case-insensitive without lower(). */
  Optional<Customer> findFirstByEmailAndDeletedAtIsNull(String email);

  Optional<Customer> findFirstByPhoneAndDeletedAtIsNull(String phone);

  Optional<Customer> findFirstByMobileAndDeletedAtIsNull(String mobile);

  /** Live customers with this email (CITEXT, so case-insensitive). Matching: LEAD-R-10. */
  @Query("select c.id from Customer c where c.deletedAt is null and c.email = :email")
  java.util.List<Long> findIdsByEmail(
      @org.springframework.data.repository.query.Param("email") String email);

  /** Live customers whose phone or mobile is any of these forms of one number. */
  @Query(
      "select c.id from Customer c where c.deletedAt is null"
          + " and (c.phone in :phones or c.mobile in :phones)")
  java.util.List<Long> findIdsByPhones(
      @org.springframework.data.repository.query.Param("phones")
          java.util.Collection<String> phones);
}
