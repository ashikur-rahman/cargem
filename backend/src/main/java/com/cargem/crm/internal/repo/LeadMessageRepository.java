package com.cargem.crm.internal.repo;

import com.cargem.crm.internal.domain.LeadMessage;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LeadMessageRepository extends JpaRepository<LeadMessage, Long> {}
