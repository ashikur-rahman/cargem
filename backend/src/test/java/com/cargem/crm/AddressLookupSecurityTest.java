package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** EP-ADDR-001 permissions (ADR-114). The test configuration has no key, so no call leaves. */
@Tag("security")
class AddressLookupSecurityTest extends IntegrationTestBase {

  private static final String LOOKUP = "/api/v1/address-lookup?postcode=RM138AA";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Test
  @DisplayName("only customers.edit_details may look up a postcode; without a key it is 503")
  void onlyEditorsLookUp() {
    int run = RUN.incrementAndGet();
    HttpSession sales = as("addr.sales" + run + "@example.test", "SALES_EXECUTIVE");
    HttpSession manager = as("addr.manager" + run + "@example.test", "SALES_MANAGER");
    assertThat(sales.getRaw(LOOKUP).getStatusCode().value()).isEqualTo(403);
    assertThat(asAnonymous().getRaw(LOOKUP).getStatusCode().value()).isIn(401, 403);
    assertThat(manager.getRaw(LOOKUP).getStatusCode().value()).isEqualTo(503);
    assertThat(manager.getRaw("/api/v1/address-lookup?postcode=nonsense").getStatusCode().value())
        .isEqualTo(422);
  }
}
