package com.cargem.crm.internal.repo;

import com.cargem.crm.internal.domain.WhatsAppConversation;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WhatsAppConversationRepository extends JpaRepository<WhatsAppConversation, Long> {

  Optional<WhatsAppConversation> findByPublicId(UUID publicId);

  Optional<WhatsAppConversation> findByPhoneNumberIdAndWaUserId(String number, String waUserId);

  Optional<WhatsAppConversation> findByPhoneNumberIdAndCustomerPhone(String number, String phone);

  Optional<WhatsAppConversation> findFirstByPhoneNumberIdAndLeadIdOrderByLastMessageAtDesc(
      String number, Long leadId);

  Optional<WhatsAppConversation> findFirstByPhoneNumberIdAndCustomerIdOrderByLastMessageAtDesc(
      String number, Long customerId);

  List<WhatsAppConversation> findTop20ByHoldReasonNotNullOrderByLastMessageAtDesc();
}
