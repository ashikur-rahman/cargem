package com.cargem.crm.api;

import java.util.Collection;
import java.util.Map;

/**
 * What the lead board needs of finance, which the documents module keeps (ADR-149): a lead whose
 * finance is under way or approved is hot. The documents module already depends on this package, so
 * it implements the port and CRM never reads its tables.
 */
public interface FinanceProgressPort {

  /** Of these leads, those with finance {@code IN_PROGRESS} or {@code APPROVED}, and which. */
  Map<Long, String> underWay(long dealershipId, Collection<Long> leadIds);
}
