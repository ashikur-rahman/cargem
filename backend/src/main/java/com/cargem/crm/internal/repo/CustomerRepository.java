package com.cargem.crm.internal.repo;

import com.cargem.crm.internal.domain.Customer;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

  Optional<Customer> findByPublicIdAndDeletedAtIsNull(UUID publicId);

  /** Email is CITEXT, so this comparison is case-insensitive without lower(). */
  Optional<Customer> findFirstByEmailAndDeletedAtIsNull(String email);

  Optional<Customer> findFirstByPhoneAndDeletedAtIsNull(String phone);

  Optional<Customer> findFirstByMobileAndDeletedAtIsNull(String mobile);
}
