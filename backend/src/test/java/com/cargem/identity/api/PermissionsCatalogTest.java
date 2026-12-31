package com.cargem.identity.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Verifies the compile-time permission constants against the canonical catalog.
 *
 * <p>Endpoints reference {@link Permissions} constants rather than string literals. That prevents
 * typos at the call site, but it cannot prevent a constant whose value is not in the database — a
 * permission that exists in code and not in the catalog denies everyone, silently. This test is the
 * bridge between the two, and it also asserts the count so that adding a permission forces an
 * intentional update rather than a quiet divergence.
 */
class PermissionsCatalogTest {

  /** The 31 codes from docs/architecture/SECURITY_DESIGN.md §4.2. */
  private static final List<String> CATALOG =
      List.of(
          "inventory.view",
          "inventory.create",
          "inventory.update",
          "inventory.approve",
          "inventory.publish",
          "inventory.archive",
          "inventory.view_cost",
          "inventory.view_profit",
          "inventory.update_pricing",
          "inventory.manage_documents",
          "inventory.manage_inspection",
          "inventory.manage_preparation",
          "inventory.reserve",
          "inventory.sell",
          "purchases.view",
          "purchases.manage",
          "purchases.approve",
          "suppliers.view",
          "suppliers.manage",
          "customers.view",
          "customers.manage",
          "reports.view",
          "reports.export",
          "users.view",
          "users.manage",
          "roles.view",
          "roles.manage",
          "audit.view",
          "dashboard.view",
          "settings.view",
          "settings.manage",
          "documents.read_templates",
          "documents.manage_templates",
          "documents.generate",
          "documents.acknowledge",
          "crm.move_lead",
          "crm.manage_activity",
          "crm.configure",
          "crm.view_lead",
          "crm.assign_lead",
          "sales.move_deal",
          "sales.reorder_queue",
          "integrations.manage",
          "integrations.view",
          // ADR-104, 2026-12-16
          "customers.edit_details",
          // ADR-124, 2026-12-17
          "documents.view_customer_files",
          "documents.verify",
          // ADR-125, 2026-12-18
          "chat.use",
          "chat.create_group",
          "chat.monitor",
          // ADR-128, 2026-12-18
          "customers.directory",
          // ADR-137, 2026-12-21
          "diary.use",
          "diary.arrival_alerts",
          // ADR-140, 2026-12-24
          "diary.book_for_others",
          "whatsapp.use");

  private static List<String> constants() {
    List<String> values = new ArrayList<>();
    for (Field field : Permissions.class.getDeclaredFields()) {
      if (Modifier.isStatic(field.getModifiers())
          && Modifier.isPublic(field.getModifiers())
          && field.getType() == String.class) {
        try {
          values.add((String) field.get(null));
        } catch (IllegalAccessException e) {
          throw new IllegalStateException(e);
        }
      }
    }
    return values;
  }

  @Test
  @DisplayName("the catalog still has exactly 55 codes")
  void catalogSize() {
    assertThat(CATALOG).hasSize(55);
    assertThat(CATALOG).doesNotHaveDuplicates();
  }

  @Test
  @DisplayName("every Permissions constant exists in the catalog")
  void constantsAreCatalogued() {
    assertThat(constants()).isNotEmpty().allMatch(CATALOG::contains);
  }

  @Test
  @DisplayName("every catalog code has a constant, so nothing is unreachable in code")
  void catalogIsFullyExposed() {
    assertThat(CATALOG).allMatch(constants()::contains);
  }

  @Test
  @DisplayName("constants and catalog have the same size, so neither has drifted")
  void sameSize() {
    assertThat(constants()).hasSize(CATALOG.size());
  }

  @Test
  @DisplayName("every code follows the resource.action shape the database check enforces")
  void shapeMatchesDatabaseConstraint() {
    assertThat(CATALOG).allMatch(code -> code.matches("^[a-z_]+\\.[a-z_]+$"));
  }
}
