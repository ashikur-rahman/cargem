package com.cargem.documents.internal.service;

import com.cargem.crm.api.LeadDocumentsPort;
import com.cargem.documents.api.CustomerDocumentDtos;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * EP-DOC-031: the IDD and finance state of each card on the lead board, read in two queries for the
 * whole board. The IDD state is the customer's (IDD-R-9), the same rule as the lead's documents
 * card; finance is the lead's latest application.
 */
@Service
public class BoardMarkerService {

  private static final Set<String> OPEN = Set.of("SENT", "VIEWED");

  private final JdbcTemplate jdbc;
  private final LeadDocumentsPort crm;
  private final CustomerDocumentService documents;
  private final Clock clock;

  public BoardMarkerService(
      JdbcTemplate jdbc, LeadDocumentsPort crm, CustomerDocumentService documents, Clock clock) {
    this.jdbc = jdbc;
    this.crm = crm;
    this.documents = documents;
    this.clock = clock;
  }

  private record Idd(String status, Instant at) {}

  private record Finance(String status, Instant at) {}

  @Transactional(readOnly = true)
  public List<CustomerDocumentDtos.BoardMarker> markers(List<String> leadPublicIds) {
    List<LeadDocumentsPort.VisibleLead> leads = crm.visibleLeads(leadPublicIds);
    if (leads.isEmpty()) {
      return List.of();
    }
    long d = documents.me().dealershipId();
    Long[] customerIds =
        leads.stream()
            .map(LeadDocumentsPort.VisibleLead::customerId)
            .filter(c -> c != null)
            .distinct()
            .toArray(Long[]::new);
    Long[] leadIds = leads.stream().map(LeadDocumentsPort.VisibleLead::leadId).toArray(Long[]::new);
    Instant now = clock.instant();

    Map<Long, Idd> idd = new HashMap<>();
    if (customerIds.length > 0) {
      jdbc.query(
          con -> {
            var ps =
                con.prepareStatement(
                    "SELECT DISTINCT ON (customer_id) customer_id, status, expires_at, sent_at,"
                        + " completed_at FROM generated_documents WHERE dealership_id = ?"
                        + " AND template_code = 'IDD' AND status <> 'CANCELLED'"
                        + " AND customer_id = ANY(?) ORDER BY customer_id, created_at DESC, id DESC");
            ps.setLong(1, d);
            ps.setArray(2, con.createArrayOf("bigint", customerIds));
            return ps;
          },
          rs -> {
            String status = rs.getString("status");
            Instant expires = instant(rs.getTimestamp("expires_at"));
            Instant sent = instant(rs.getTimestamp("sent_at"));
            Instant completed = instant(rs.getTimestamp("completed_at"));
            Instant at = sent;
            if (CustomerDocumentService.COMPLETE.contains(status)) {
              at = completed;
              if (completed != null
                  && completed.plus(CustomerDocumentService.IDD_VALIDITY).isBefore(now)) {
                status = "EXPIRED";
              }
            } else if (OPEN.contains(status) && expires != null && expires.isBefore(now)) {
              status = "EXPIRED";
            } else if ("PENDING".equals(status)) {
              status = "NOT_SENT";
            }
            idd.put(rs.getLong("customer_id"), new Idd(status, at));
          });
    }

    Map<Long, Finance> finance = new HashMap<>();
    jdbc.query(
        con -> {
          var ps =
              con.prepareStatement(
                  "SELECT DISTINCT ON (lead_id) lead_id, status, updated_at FROM finance_applications"
                      + " WHERE dealership_id = ? AND lead_id = ANY(?)"
                      + " ORDER BY lead_id, created_at DESC, id DESC");
          ps.setLong(1, d);
          ps.setArray(2, con.createArrayOf("bigint", leadIds));
          return ps;
        },
        rs -> {
          finance.put(
              rs.getLong("lead_id"),
              new Finance(rs.getString("status"), instant(rs.getTimestamp("updated_at"))));
        });

    List<CustomerDocumentDtos.BoardMarker> out = new ArrayList<>();
    for (LeadDocumentsPort.VisibleLead lead : leads) {
      Idd i = lead.customerId() == null ? null : idd.get(lead.customerId());
      Finance f = finance.get(lead.leadId());
      out.add(
          new CustomerDocumentDtos.BoardMarker(
              lead.publicId(),
              i == null ? "NOT_SENT" : i.status(),
              i == null ? null : i.at(),
              f == null ? "NOT_STARTED" : f.status(),
              f == null ? null : f.at()));
    }
    return out;
  }

  private static Instant instant(Timestamp t) {
    return t == null ? null : t.toInstant();
  }
}
