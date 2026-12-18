package com.cargem.crm.internal.service;

import com.cargem.crm.api.CustomerDtos;
import com.cargem.identity.api.IdentityPort;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The customer list (EP-CUST-008, ADR-128): every customer of the caller's dealership with their
 * contact details, registrations of interest, lead sources and lead counts, filtered by source and
 * searched by name, email, phone or registration.
 *
 * <p>Every query names the caller's dealership (ADR-045). Sort and filter values come from a
 * whitelist; free text is a bound parameter.
 */
@Service
public class CustomerDirectoryService {

  public static final int MAX_SIZE = 100;

  private static final Map<String, String> SORTS =
      Map.of(
          "recent", "last_enquiry_at DESC NULLS LAST, c.id DESC",
          "name", "LOWER(name) ASC, c.id",
          "leads", "leads DESC, c.id DESC");

  // Registrations of interest: from the profile and from every lead of the customer.
  private static final String VRMS =
      "ARRAY(SELECT DISTINCT v FROM ("
          + " SELECT i.vrm AS v FROM customer_vehicle_interests i"
          + "  WHERE i.customer_id = c.id AND i.dealership_id = c.dealership_id"
          + " UNION SELECT l.vehicle_vrm FROM leads l"
          + "  WHERE l.customer_id = c.id AND l.dealership_id = c.dealership_id"
          + "  AND l.vehicle_vrm IS NOT NULL) x ORDER BY v)";

  // Every source that brought the customer in: the acquisition source and each lead's touches.
  private static final String SOURCE_IDS =
      "SELECT c.acquisition_source_id WHERE c.acquisition_source_id IS NOT NULL"
          + " UNION SELECT l.source_id FROM leads l"
          + "  WHERE l.customer_id = c.id AND l.dealership_id = c.dealership_id"
          + " UNION SELECT t.source_id FROM lead_source_touches t"
          + "  JOIN leads l ON l.id = t.lead_id AND l.dealership_id = t.dealership_id"
          + "  WHERE l.customer_id = c.id AND t.dealership_id = c.dealership_id";

  private static final String BASE =
      "SELECT c.id, c.public_id::text AS public_id,"
          + " COALESCE(NULLIF(TRIM(CONCAT_WS(' ', c.first_name, c.last_name)), ''), c.company_name,"
          + "   c.email, c.mobile, c.telephone, 'Unknown') AS name,"
          + " NULLIF(CONCAT_WS(', ', NULLIF(c.address_line1, ''), NULLIF(c.address_line2, ''),"
          + "   NULLIF(c.city, ''), NULLIF(c.county, '')), '') AS address,"
          + " c.postcode, c.mobile, c.telephone, c.email,"
          + " "
          + VRMS
          + " AS vrms,"
          + " ARRAY(SELECT s.code FROM lead_sources s WHERE s.id IN ("
          + SOURCE_IDS
          + ") ORDER BY s.code) AS sources,"
          + " (SELECT count(*) FROM leads l WHERE l.customer_id = c.id"
          + "   AND l.dealership_id = c.dealership_id) AS leads,"
          + " (SELECT count(*) FROM leads l WHERE l.customer_id = c.id"
          + "   AND l.dealership_id = c.dealership_id"
          + "   AND l.won_at IS NULL AND l.lost_at IS NULL) AS open_leads,"
          + " (SELECT max(l.created_at) FROM leads l WHERE l.customer_id = c.id"
          + "   AND l.dealership_id = c.dealership_id) AS last_enquiry_at"
          + " FROM customers c"
          + " WHERE c.dealership_id = ? AND c.deleted_at IS NULL";

  private final JdbcTemplate jdbc;
  private final IdentityPort identity;

  public CustomerDirectoryService(JdbcTemplate jdbc, IdentityPort identity) {
    this.jdbc = jdbc;
    this.identity = identity;
  }

  @Transactional(readOnly = true)
  public CustomerDtos.DirectoryPage list(
      String q, String source, String sort, Integer page, Integer size) {
    long dealership =
        identity
            .currentUser()
            .orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED))
            .dealershipId();
    int p = page == null ? 0 : page;
    int n = size == null ? 25 : size;
    if (p < 0 || n < 1) {
      throw new DomainException(ErrorCode.INVALID_RANGE, "page and size must be positive");
    }
    if (n > MAX_SIZE) {
      throw new DomainException(ErrorCode.MAX_PAGE_SIZE_EXCEEDED);
    }
    String order = SORTS.get(sort == null || sort.isBlank() ? "recent" : sort.trim());
    if (order == null) {
      throw new DomainException(ErrorCode.INVALID_SORT_FIELD);
    }

    StringBuilder where = new StringBuilder();
    List<Object> args = new ArrayList<>(List.of(dealership));
    if (source != null && !source.isBlank()) {
      where.append(
          " AND EXISTS (SELECT 1 FROM lead_sources s WHERE s.code = ? AND s.id IN ("
              + SOURCE_IDS
              + "))");
      args.add(source.trim().toUpperCase(Locale.ROOT));
    }
    if (q != null && !q.isBlank()) {
      String text = "%" + q.trim().toLowerCase(Locale.ROOT).replace("%", "").replace("_", "") + "%";
      String digits = q.replaceAll("\\D", "");
      String vrm = q.replaceAll("\\s", "").toUpperCase(Locale.ROOT);
      where.append(
          " AND (LOWER(CONCAT_WS(' ', c.first_name, c.last_name, c.company_name)) LIKE ?"
              + " OR LOWER(c.email) LIKE ?"
              + " OR LOWER(c.postcode) LIKE ?"
              + " OR EXISTS (SELECT 1 FROM customer_vehicle_interests i WHERE i.customer_id = c.id"
              + "   AND i.dealership_id = c.dealership_id AND REPLACE(i.vrm, ' ', '') = ?)"
              + " OR EXISTS (SELECT 1 FROM leads l WHERE l.customer_id = c.id"
              + "   AND l.dealership_id = c.dealership_id"
              + "   AND REPLACE(l.vehicle_vrm, ' ', '') = ?)");
      args.addAll(List.of(text, text, text, vrm, vrm));
      if (digits.length() >= 6) {
        // Phones are stored as +44…; match the last digits the user typed.
        String tail = "%" + (digits.startsWith("0") ? digits.substring(1) : digits);
        where.append(" OR c.mobile LIKE ? OR c.telephone LIKE ?");
        args.addAll(List.of(tail, tail));
      }
      where.append(")");
    }

    Long total =
        jdbc.queryForObject(
            "SELECT count(*) FROM customers c WHERE c.dealership_id = ? AND c.deleted_at IS NULL"
                + where,
            Long.class,
            args.toArray());
    List<Object> pageArgs = new ArrayList<>(args);
    pageArgs.add(n);
    pageArgs.add((long) p * n);
    List<CustomerDtos.DirectoryItem> rows =
        jdbc.query(
            "SELECT * FROM (" + BASE + where + ") c ORDER BY " + order + " LIMIT ? OFFSET ?",
            (rs, i) -> item(rs),
            pageArgs.toArray());
    return new CustomerDtos.DirectoryPage(rows, p, n, total == null ? 0 : total);
  }

  /** EP-CUST-008 filter: the sources that can be chosen. */
  @Transactional(readOnly = true)
  public List<String> sourceCodes() {
    long dealership =
        identity
            .currentUser()
            .orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED))
            .dealershipId();
    return jdbc.queryForList(
        "SELECT code FROM lead_sources WHERE dealership_id = ? ORDER BY code",
        String.class,
        dealership);
  }

  private static CustomerDtos.DirectoryItem item(ResultSet rs) throws SQLException {
    Timestamp last = rs.getTimestamp("last_enquiry_at");
    return new CustomerDtos.DirectoryItem(
        rs.getString("public_id"),
        rs.getString("name"),
        rs.getString("address"),
        rs.getString("postcode"),
        rs.getString("mobile"),
        rs.getString("telephone"),
        rs.getString("email"),
        strings(rs.getArray("vrms")),
        strings(rs.getArray("sources")),
        rs.getLong("leads"),
        rs.getLong("open_leads"),
        last == null ? null : last.toInstant());
  }

  private static List<String> strings(Array array) throws SQLException {
    if (array == null) {
      return List.of();
    }
    return Arrays.stream((Object[]) array.getArray()).map(String::valueOf).toList();
  }
}
