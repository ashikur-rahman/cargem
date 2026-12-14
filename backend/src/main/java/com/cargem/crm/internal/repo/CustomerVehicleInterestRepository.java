package com.cargem.crm.internal.repo;

import com.cargem.crm.internal.domain.CustomerVehicleInterest;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerVehicleInterestRepository
    extends JpaRepository<CustomerVehicleInterest, Long> {

  List<CustomerVehicleInterest> findByCustomerIdOrderByCreatedAtAsc(long customerId);

  boolean existsByCustomerIdAndVrm(long customerId, String vrm);
}
