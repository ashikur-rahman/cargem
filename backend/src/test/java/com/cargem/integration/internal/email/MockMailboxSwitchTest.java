package com.cargem.integration.internal.email;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cargem.integration.api.EmailIntakeDtos;
import com.cargem.integration.internal.service.EmailIngestionService;
import com.cargem.platform.api.error.DomainException;
import java.time.Clock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MockMailboxSwitchTest {

  @Test
  @DisplayName("with the mock mailbox switched off, an upload is not found and nothing is stored")
  void mockMailboxIsOffByDefault() {
    EmailIngestionService service =
        new EmailIngestionService(null, null, null, null, Clock.systemUTC(), false, null);
    assertThatThrownBy(
            () -> service.ingestMock(new EmailIntakeDtos.MockEmailRequest("x.eml", "eA==")))
        .isInstanceOf(DomainException.class)
        .hasMessageContaining("not enabled");
  }
}
