package com.cargem.documents.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Every starter template must be savable, or the first edit of it would be refused (TPL-R-4). */
class StarterCatalogueTest {

  @Test
  @DisplayName("every starter template passes the same checks an administrator's save does")
  void startersAreValid() {
    for (StarterCatalogue.Starter s : StarterCatalogue.ALL) {
      assertThat(
              TemplateEngine.validateDefinition(
                  s.kind(),
                  s.subject(),
                  s.body(),
                  s.consent(),
                  s.fields(),
                  s.acknowledgement(),
                  s.signature(),
                  s.linkDays()))
          .as(s.code())
          .isEmpty();
      assertThat(DocumentTemplateService.CATEGORIES).as(s.code()).contains(s.category());
    }
  }
}
