package com.cargem.crm.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.crm.internal.domain.Lead;
import com.cargem.crm.internal.repo.LeadRepository;
import com.cargem.identity.api.IdentityPort;
import java.time.Instant;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * ADR-163: an open lead a manager hid from the board is back on it as soon as something arrives
 * from its customer: a new enquiry by any way in, a WhatsApp message, news of their deal from a
 * provider, or a document signed or a file sent through a link. The salesperson who has the lead
 * finds a task in the bell and on My day. Without this the enquiry joined the hidden lead and
 * nobody saw it.
 */
@Service
public class LeadReturnService {

  static final String BACK = "Back on the board: the customer got in touch again";

  private final LeadRepository leads;
  private final ActivityService activities;
  private final IdentityPort identity;
  private final AuditPort audit;
  private final JdbcTemplate jdbc;

  public LeadReturnService(
      LeadRepository leads,
      ActivityService activities,
      IdentityPort identity,
      AuditPort audit,
      JdbcTemplate jdbc) {
    this.leads = leads;
    this.activities = activities;
    this.identity = identity;
    this.audit = audit;
    this.jdbc = jdbc;
  }

  /**
   * Something arrived from this lead's customer. Nothing happens to a lead that is on the board, or
   * that is won or lost. Needs nobody signed in; a salesperson who enters the enquiry on their own
   * lead is not reminded of what they just did.
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public void customerBack(Lead lead, Instant now) {
    if (!lead.isBoardHidden() || !lead.isOpen()) {
      return;
    }
    lead.setBoardHidden(false, null, now);
    leads.save(lead);
    audit.record(
        AuditAction.LEAD_BOARD_VISIBILITY_CHANGED,
        "LEAD",
        lead.getId(),
        null,
        "back on the board: the customer got in touch",
        Map.of("hidden", false));
    Long owner = lead.getAssignedUserId();
    Long by = identity.currentUser().map(IdentityPort.CurrentUser::id).orElse(null);
    if (owner != null && !owner.equals(by)) {
      activities.remind(lead.getDealershipId(), lead.getId(), owner, BACK, now);
    }
  }

  /**
   * The same by id, for what a customer does through a link. The lead is locked before it is read:
   * a colleague saving it at that moment must not turn the customer's signature away.
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public void customerBack(long dealershipId, long leadId, Instant now) {
    boolean hidden =
        !jdbc.queryForList(
                "SELECT id FROM leads WHERE id = ? AND dealership_id = ?"
                    + " AND board_hidden_at IS NOT NULL FOR UPDATE",
                Long.class,
                leadId,
                dealershipId)
            .isEmpty();
    if (hidden) {
      leads.findById(leadId).ifPresent(lead -> customerBack(lead, now));
    }
  }
}
