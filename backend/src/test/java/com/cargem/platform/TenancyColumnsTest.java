package com.cargem.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;

/**
 * V21 and V21_1 as the application uses them. Written for the expand step, when rows landed in
 * Cargem through the transitional defaults; since V22 the application writes the dealership itself
 * (ADR-096) and every assertion here still holds, now through that path.
 */
@Tag("integration")
class TenancyColumnsTest extends IntegrationTestBase {

  private static final String LEADS = "/api/v1/crm/leads";
  private static final String CUSTOMERS = "/api/v1/crm/customers";

  @AfterEach
  void removeTestRows() {
    jdbc.execute("TRUNCATE user_activity_log");
    jdbc.update("UPDATE dealerships SET default_site_id = NULL WHERE code <> 'CARGEM'");
    jdbc.update(
        "DELETE FROM sites WHERE dealership_id IN (SELECT id FROM dealerships WHERE code <> 'CARGEM')");
    jdbc.update("DELETE FROM dealerships WHERE code <> 'CARGEM'");
  }

  @Test
  @DisplayName("a lead created by the current application lands in Cargem at Rainham")
  void newLeadLandsInCargemAtTheDefaultSite() throws Exception {
    HttpSession controller = as("controller@example.test", "SALES_CONTROLLER");
    String unique = UUID.randomUUID().toString().substring(0, 8);
    ResponseEntity<String> created =
        controller.post(
            LEADS,
            """
            {"firstName":"Lead","lastName":"%s","email":"lead-%s@example.test","sourceCode":"AUTOTRADER"}
            """
                .formatted(unique, unique));
    assertThat(created.getStatusCode().value()).as(created.getBody()).isEqualTo(201);
    String publicId = mapper.readTree(created.getBody()).get("publicId").asText();

    assertThat(
            jdbc.queryForObject(
                "SELECT d.code || '/' || s.code FROM leads l"
                    + " JOIN dealerships d ON d.id = l.dealership_id"
                    + " JOIN sites s ON s.id = l.site_id WHERE l.public_id = ?::uuid",
                String.class,
                publicId))
        .isEqualTo("CARGEM/RAINHAM");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM customers c JOIN leads l ON l.customer_id = c.id"
                    + " WHERE l.public_id = ?::uuid AND c.dealership_id = l.dealership_id",
                Integer.class,
                publicId))
        .isEqualTo(1);
  }

  @Test
  @DisplayName("customers, role assignments and audit rows written today are Cargem's")
  void otherWritesLandInCargem() {
    HttpSession reception = as("reception@example.test", "RECEPTIONIST");
    String unique = UUID.randomUUID().toString().substring(0, 8);
    ResponseEntity<String> created =
        reception.post(
            CUSTOMERS,
            """
            {"firstName":"Walk","lastName":"In","email":"walkin-%s@example.test"}
            """
                .formatted(unique));
    assertThat(created.getStatusCode().value()).as(created.getBody()).isEqualTo(201);

    long cargem =
        jdbc.queryForObject("SELECT id FROM dealerships WHERE code = 'CARGEM'", Long.class);
    for (String table : new String[] {"customers", "user_roles", "audit_logs"}) {
      assertThat(
              jdbc.queryForObject(
                  "SELECT count(*) FROM " + table + " WHERE dealership_id IS DISTINCT FROM ?",
                  Integer.class,
                  cargem))
          .as(table)
          .isZero();
    }
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE support_grant_id IS NOT NULL",
                Integer.class))
        .isZero();
  }

  @Test
  @DisplayName("the V12 placeholder yard areas and every vehicle are at no site")
  void yardAreasAndVehiclesHaveNoSite() {
    assertThat(
            jdbc.queryForObject(
                """
                SELECT count(*) FROM stock_locations
                WHERE site_id IS NOT NULL
                  AND code IN ('FORECOURT-A', 'FORECOURT-B', 'WORKSHOP', 'OFFSITE')
                """,
                Integer.class))
        .isZero();
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM vehicles WHERE current_site_id IS NOT NULL", Integer.class))
        .isZero();
  }

  @Test
  @DisplayName("a yard area cannot point at another dealership's site")
  void yardAreaSiteStaysInsideItsDealership() {
    long other =
        jdbc.queryForObject(
            "INSERT INTO dealerships (code, name) VALUES ('OTHER', 'Other') RETURNING id",
            Long.class);
    long otherSite =
        jdbc.queryForObject(
            "INSERT INTO sites (dealership_id, code, name) VALUES (?, 'X1', 'X1') RETURNING id",
            Long.class,
            other);
    long location =
        jdbc.queryForObject("SELECT id FROM stock_locations ORDER BY id LIMIT 1", Long.class);
    assertThatThrownBy(
            () ->
                jdbc.update(
                    "UPDATE stock_locations SET site_id = ? WHERE id = ?", otherSite, location))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  @DisplayName("the activity log is partitioned by time, empty, and accepts a well-formed row")
  void activityLogIsReady() {
    assertThat(
            jdbc.queryForObject(
                "SELECT partstrat FROM pg_partitioned_table WHERE partrelid = 'user_activity_log'::regclass",
                String.class))
        .isEqualTo("r");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM user_activity_log", Integer.class))
        .isZero();

    jdbc.update(
        "INSERT INTO user_activity_log (user_id, activity, http_method, route, status_code, duration_ms)"
            + " VALUES (1, 'PAGE_VIEW', 'GET', '/api/v1/crm/leads/{publicId}', 200, 12)");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM user_activity_log_default", Integer.class))
        .isEqualTo(1);

    assertThatThrownBy(
            () -> jdbc.update("INSERT INTO user_activity_log (activity) VALUES ('page view')"))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(
            () ->
                jdbc.update(
                    "INSERT INTO user_activity_log (activity, status_code) VALUES ('X1', 42)"))
        .isInstanceOf(DataIntegrityViolationException.class);
  }
}
