package com.cargem.platform.arch;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Enforces the module boundaries from docs/architecture/SYSTEM_ARCHITECTURE.md §3.
 *
 * <p>These rules are the executable form of the architecture. Without them, a "quick import" of
 * another module's repository is the first step towards a ball of mud that no longer deploys
 * independently, cannot be tested in isolation, and hides accidental coupling.
 */
class ModuleBoundaryTest {

  private static JavaClasses classes;

  @BeforeAll
  static void importClasses() {
    classes =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.cargem");
  }

  @Test
  @DisplayName("no module may import another module's internal packages")
  void internalsArePrivate() {
    ArchRule rule =
        noClasses()
            .that()
            .resideOutsideOfPackage("..internal..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..internal..")
            .because(
                "cross-module access must go through the module's api package (SYSTEM_ARCHITECTURE §3)");
    rule.check(classes);
  }

  @Test
  @DisplayName("platform is the foundation and depends on no other module")
  void platformDependsOnNothing() {
    ArchRule rule =
        noClasses()
            .that()
            .resideInAPackage("com.cargem.platform..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                "com.cargem.identity..",
                "com.cargem.inventory..",
                "com.cargem.procurement..",
                "com.cargem.sales..",
                "com.cargem.dashboard..",
                "com.cargem.reporting..",
                "com.cargem.notification..")
            .because("platform must not depend on any business module");
    rule.check(classes);
  }

  @Test
  @DisplayName("controllers never talk to repositories directly")
  void controllersDoNotUseRepositories() {
    ArchRule rule =
        noClasses()
            .that()
            .resideInAPackage("..web..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..repo..")
            .because("the path is controller -> service -> repository");
    rule.check(classes);
  }

  @Test
  @DisplayName("entities are confined to their module's internal packages")
  void entitiesStayInternal() {
    ArchRule rule =
        classes()
            .that()
            .areAnnotatedWith(jakarta.persistence.Entity.class)
            .should()
            .resideInAPackage("..internal..")
            .because("entities must never leak out of a module or reach a controller");
    rule.check(classes);
  }

  @Test
  @DisplayName("api packages contain no persistence or web types")
  void apiPackagesAreClean() {
    ArchRule rule =
        noClasses()
            .that()
            .resideInAPackage("com.cargem.*.api..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("jakarta.persistence..", "org.springframework.web..")
            .because("the api package is a thin contract, not a place for JPA or controllers");
    rule.check(classes);
  }
}
