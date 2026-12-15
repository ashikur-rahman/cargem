package com.cargem.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cargem.crm.internal.domain.Lead;
import com.cargem.crm.internal.domain.LeadSource;
import com.cargem.platform.api.tenancy.DealershipScoped;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Table;
import jakarta.persistence.metamodel.EntityType;
import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.hibernate.annotations.TenantId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * The database itself keeps rows inside their dealership (V22), whatever the application does, and
 * every mapped entity on a dealership table is scoped by Hibernate (ADR-096).
 */
@Tag("integration")
class TenancyContractSchemaTest extends IntegrationTestBase {

  /**
   * Entities on a dealership table that are scoped explicitly instead of by {@code @TenantId},
   * because they are read before any dealership is in scope. Each is justified on the class itself.
   */
  private static final Map<String, String> EXPLICITLY_SCOPED =
      Map.of(
          "user_roles", "read during sign-in and the session check",
          "audit_logs", "nullable; an event can precede any dealership");

  @Autowired private SecondDealership dealerships;
  @Autowired private EntityManagerFactory entityManagerFactory;

  private SecondDealership.Ids other;
  private long cargem;

  @BeforeEach
  void twoDealerships() {
    dealerships.removeAllButCargem();
    other = dealerships.create();
    cargem = dealerships.cargemId();
  }

  @AfterEach
  void removeSecondDealership() {
    dealerships.removeAllButCargem();
  }

  @Test
  @DisplayName("a row without a dealership is refused")
  void dealershipIsRequired() {
    assertThatThrownBy(
            () ->
                jdbc.update("INSERT INTO customers (first_name, last_name) VALUES ('No', 'Owner')"))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  @DisplayName("a lead cannot point at another dealership's customer, source, stage or site")
  void leadStaysInsideItsDealership() {
    long customer = customer(cargem);
    assertThatThrownBy(() -> lead(other.id(), customer, other.id(), other.defaultSiteId()))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> lead(other.id(), customer(other.id()), cargem, other.defaultSiteId()))
        .isInstanceOf(DataIntegrityViolationException.class);
    long cargemSite =
        jdbc.queryForObject(
            "SELECT default_site_id FROM dealerships WHERE id = ?", Long.class, cargem);
    assertThatThrownBy(() -> lead(other.id(), customer(other.id()), other.id(), cargemSite))
        .isInstanceOf(DataIntegrityViolationException.class);

    // Everything in its own dealership is accepted.
    lead(other.id(), customer(other.id()), other.id(), other.defaultSiteId());
  }

  @Test
  @DisplayName("a role, a team place or a lead can only go to a member of that dealership")
  void peopleMustBeMembers() {
    long cargemUser = users.createActive("cargem.member@example.test", "SALES_CONTROLLER").getId();
    int role =
        jdbc.queryForObject("SELECT id FROM roles WHERE code = 'SALES_CONTROLLER'", Integer.class);

    assertThatThrownBy(
            () ->
                jdbc.update(
                    "INSERT INTO user_roles (user_id, dealership_id, role_id) VALUES (?, ?, ?)",
                    cargemUser,
                    other.id(),
                    role))
        .isInstanceOf(DataIntegrityViolationException.class);

    long team =
        jdbc.queryForObject(
            "INSERT INTO teams (dealership_id, code, name) VALUES (?, 'SALES', 'Sales') RETURNING id",
            Long.class,
            other.id());
    assertThatThrownBy(
            () ->
                jdbc.update(
                    "INSERT INTO team_members (team_id, user_id, dealership_id) VALUES (?, ?, ?)",
                    team,
                    cargemUser,
                    other.id()))
        .isInstanceOf(DataIntegrityViolationException.class);

    long lead = lead(other.id(), customer(other.id()), other.id(), other.defaultSiteId());
    assertThatThrownBy(
            () ->
                jdbc.update("UPDATE leads SET assigned_user_id = ? WHERE id = ?", cargemUser, lead))
        .isInstanceOf(DataIntegrityViolationException.class);
    jdbc.update("DELETE FROM teams WHERE id = ?", team);
  }

  @Test
  @DisplayName("codes are unique within a dealership, not across dealerships")
  void codesArePerDealership() {
    // The second dealership already holds Cargem's lead source codes.
    assertThat(
            jdbc.queryForObject(
                "SELECT count(DISTINCT dealership_id) FROM lead_sources WHERE code = 'AUTOTRADER'",
                Integer.class))
        .isEqualTo(2);
    assertThatThrownBy(
            () ->
                jdbc.update(
                    "INSERT INTO lead_sources (dealership_id, code, label) VALUES (?, 'AUTOTRADER', 'Again')",
                    other.id()))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  @DisplayName("Hibernate scopes find-by-id and lazy loads, and with no dealership finds nothing")
  void scopingCoversFindByIdAndLazyLoads() {
    long cargemSource =
        jdbc.queryForObject(
            "SELECT min(id) FROM lead_sources WHERE dealership_id = ?", Long.class, cargem);
    long otherSource =
        jdbc.queryForObject(
            "SELECT min(id) FROM lead_sources WHERE dealership_id = ?", Long.class, other.id());
    long otherLead = lead(other.id(), customer(other.id()), other.id(), other.defaultSiteId());

    try {
      actAs(other.id());
      var em = entityManagerFactory.createEntityManager();
      try {
        assertThat(em.find(LeadSource.class, cargemSource)).isNull();
        assertThat(em.find(LeadSource.class, otherSource)).isNotNull();
        Lead lead = em.find(Lead.class, otherLead);
        assertThat(lead.getCustomer().getDealershipId()).isEqualTo(other.id());
      } finally {
        em.close();
      }

      actAs(DealershipScoped.NO_DEALERSHIP);
      em = entityManagerFactory.createEntityManager();
      try {
        assertThat(em.find(LeadSource.class, otherSource)).isNull();
        assertThat(
                em.createQuery("select count(s) from LeadSource s", Long.class).getSingleResult())
            .isZero();
      } finally {
        em.close();
      }
    } finally {
      SecurityContextHolder.clearContext();
    }
  }

  @Test
  @DisplayName("every entity on a dealership table is scoped by @TenantId, or justified")
  void everyDealershipEntityIsScoped() {
    Set<String> dealershipTables =
        new HashSet<>(
            jdbc.queryForList(
                "SELECT table_name FROM information_schema.columns"
                    + " WHERE table_schema = 'public' AND column_name = 'dealership_id'",
                String.class));
    Set<String> checked = new HashSet<>();
    for (EntityType<?> entity : entityManagerFactory.getMetamodel().getEntities()) {
      Class<?> type = entity.getJavaType();
      Table table = type.getAnnotation(Table.class);
      if (table == null || !dealershipTables.contains(table.name())) {
        continue;
      }
      checked.add(table.name());
      boolean tenantId = false;
      for (Field field : type.getDeclaredFields()) {
        tenantId |= field.isAnnotationPresent(TenantId.class);
      }
      if (EXPLICITLY_SCOPED.containsKey(table.name())) {
        assertThat(tenantId).as(type.getSimpleName() + " is scoped explicitly").isFalse();
      } else {
        assertThat(tenantId).as(type.getSimpleName() + " carries @TenantId").isTrue();
      }
    }
    // The guard is only worth something if it saw the tables it is meant to protect.
    assertThat(checked).contains("leads", "customers", "user_roles", "audit_logs", "api_clients");
  }

  // ---- helpers ------------------------------------------------------------------------------

  private static void actAs(long dealership) {
    DealershipScoped principal = () -> dealership;
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(principal, null, List.of()));
  }

  private long customer(long dealership) {
    return jdbc.queryForObject(
        "INSERT INTO customers (dealership_id, first_name, last_name) VALUES (?, 'C', 'X') RETURNING id",
        Long.class,
        dealership);
  }

  /** A lead in {@code dealership}, with source and stage taken from {@code referenceDealership}. */
  private long lead(long dealership, long customer, long referenceDealership, long site) {
    return jdbc.queryForObject(
        """
        INSERT INTO leads (dealership_id, customer_id, source_id, stage_id, site_id)
        VALUES (?, ?,
                (SELECT min(id) FROM lead_sources WHERE dealership_id = ?),
                (SELECT min(id) FROM pipeline_stages WHERE dealership_id = ?),
                ?)
        RETURNING id
        """,
        Long.class,
        dealership,
        customer,
        referenceDealership,
        referenceDealership,
        site);
  }
}
