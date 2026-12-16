package com.cargem.crm.internal.service;

import com.cargem.crm.api.CrmDtos;
import com.cargem.identity.api.IdentityPort;
import com.cargem.identity.api.Permissions;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A person's own CRM preferences (ADR-105, EP-LBC-014/015). Only the default Leads view today.
 * Every query names the caller's dealership and user; nobody reads or sets another person's choice.
 */
@Service
public class CrmPreferenceService {

  private final JdbcTemplate jdbc;
  private final IdentityPort identity;
  private final Clock clock;

  public CrmPreferenceService(JdbcTemplate jdbc, IdentityPort identity, Clock clock) {
    this.jdbc = jdbc;
    this.identity = identity;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public CrmDtos.Preferences mine() {
    IdentityPort.CurrentUser me = identity.currentUser().orElseThrow();
    List<String> stored =
        jdbc.queryForList(
            "SELECT lead_view FROM crm_user_preferences WHERE dealership_id = ? AND user_id = ?",
            String.class,
            me.dealershipId(),
            me.id());
    if (!stored.isEmpty() && (!"BOARD".equals(stored.get(0)) || canBoard(me))) {
      return new CrmDtos.Preferences(stored.get(0), true);
    }
    return new CrmDtos.Preferences(defaultView(me), false);
  }

  @Transactional
  public CrmDtos.Preferences update(CrmDtos.Preferences request) {
    IdentityPort.CurrentUser me = identity.currentUser().orElseThrow();
    String view =
        request.leadView() == null ? "" : request.leadView().trim().toUpperCase(Locale.ROOT);
    if (!view.equals("LIST") && !view.equals("BOARD")) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "leadView must be LIST or BOARD");
    }
    if (view.equals("BOARD") && !canBoard(me)) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "The board needs permission to move leads");
    }
    jdbc.update(
        "INSERT INTO crm_user_preferences (dealership_id, user_id, lead_view, updated_at)"
            + " VALUES (?, ?, ?, ?)"
            + " ON CONFLICT (dealership_id, user_id)"
            + " DO UPDATE SET lead_view = EXCLUDED.lead_view, updated_at = EXCLUDED.updated_at",
        me.dealershipId(),
        me.id(),
        view,
        Timestamp.from(clock.instant()));
    return new CrmDtos.Preferences(view, true);
  }

  /** A salesperson works the board; anyone who also assigns starts on the list (capabilities). */
  private static String defaultView(IdentityPort.CurrentUser me) {
    return canBoard(me) && !me.permissions().contains(Permissions.CRM_ASSIGN_LEAD)
        ? "BOARD"
        : "LIST";
  }

  private static boolean canBoard(IdentityPort.CurrentUser me) {
    return me.permissions().contains(Permissions.CRM_MOVE_LEAD);
  }
}
