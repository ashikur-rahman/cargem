package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.TestUserFactory;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** EP-TEAM and EP-LEAVE permissions and dealership isolation (ADR-110, AGENTS §6.1, §6.1a). */
@Tag("security")
class TeamLeaveSecurityTest extends IntegrationTestBase {

  private static final String TEAMS = "/api/v1/crm/teams";
  private static final String LEAVE = "/api/v1/crm/leave";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  private SecondDealership.Ids other;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute("TRUNCATE TABLE staff_leave");
    jdbc.execute("TRUNCATE TABLE teams CASCADE");
    other = dealerships.create();
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  @Test
  @DisplayName("System Admin, Sales Manager and Sales Controller manage teams and everyone's leave")
  void theThreeRolesMayManage() throws Exception {
    int run = RUN.incrementAndGet();
    for (String role : new String[] {"SYSTEM_ADMIN", "SALES_MANAGER", "SALES_CONTROLLER"}) {
      HttpSession s = as("tl." + role.toLowerCase() + run + "@example.test", role);
      assertThat(s.getRaw(TEAMS).getStatusCode().value()).as(role).isEqualTo(200);
      assertThat(s.post(TEAMS, Map.of("name", role + run)).getStatusCode().value())
          .as(role)
          .isEqualTo(200);
      assertThat(s.getRaw(LEAVE).getStatusCode().value()).as(role).isEqualTo(200);
    }
  }

  @Test
  @DisplayName("a sales executive is refused teams and others' leave, but keeps their own")
  void salesExecutiveOnlyOwnLeave() throws Exception {
    int run = RUN.incrementAndGet();
    HttpSession sales = as("tl.sales" + run + "@example.test", "SALES_EXECUTIVE");
    assertThat(sales.getRaw(TEAMS).getStatusCode().value()).isEqualTo(403);
    assertThat(sales.post(TEAMS, Map.of("name", "X")).getStatusCode().value()).isEqualTo(403);
    assertThat(sales.patch(TEAMS + "/1", Map.of("version", 0)).getStatusCode().value())
        .isEqualTo(403);
    assertThat(sales.put(TEAMS + "/1/members/1", Map.of()).getStatusCode().value()).isEqualTo(403);
    assertThat(sales.delete(TEAMS + "/1/members/1").getStatusCode().value()).isEqualTo(403);
    assertThat(sales.getRaw(LEAVE).getStatusCode().value()).isEqualTo(403);
    String day = LocalDate.now().toString();
    assertThat(
            sales
                .post(LEAVE, Map.of("userId", 1, "startDate", day, "endDate", day))
                .getStatusCode()
                .value())
        .isEqualTo(403);
    assertThat(sales.delete(LEAVE + "/1").getStatusCode().value()).isEqualTo(403);
    assertThat(sales.getRaw(LEAVE + "/mine").getStatusCode().value()).isEqualTo(200);
  }

  @Test
  @DisplayName("anonymous requests are refused")
  void anonymousIsRefused() {
    assertThat(asAnonymous().getRaw(TEAMS).getStatusCode().value()).isIn(401, 403);
    assertThat(asAnonymous().getRaw(LEAVE + "/mine").getStatusCode().value()).isIn(401, 403);
  }

  @Test
  @DisplayName("another dealership's team and leave are not found")
  void dealershipsAreIsolated() throws Exception {
    int run = RUN.incrementAndGet();
    HttpSession cargem = as("tl.cargem" + run + "@example.test", "SALES_MANAGER");
    long exec = users.createActive("tl.exec" + run + "@example.test", "SALES_EXECUTIVE").getId();
    long team =
        mapper
            .readTree(cargem.post(TEAMS, Map.of("name", "Iso" + run)).getBody())
            .get("teams")
            .get(0)
            .get("id")
            .asLong();
    String day = LocalDate.now().toString();
    long leave =
        mapper
            .readTree(
                cargem
                    .post(LEAVE, Map.of("userId", exec, "startDate", day, "endDate", day))
                    .getBody())
            .get("leave")
            .get(0)
            .get("id")
            .asLong();

    String name = "tl.other" + run;
    users.createActiveIn(other.id(), name + "@example.test", "SALES_MANAGER");
    HttpSession them = asAnonymous();
    them.login(name + "@example.test", TestUserFactory.PASSWORD);

    assertThat(mapper.readTree(them.getRaw(TEAMS).getBody()).get("teams")).isEmpty();
    assertThat(mapper.readTree(them.getRaw(LEAVE).getBody()).get("leave")).isEmpty();
    assertThat(
            them.patch(TEAMS + "/" + team, Map.of("name", "Taken", "version", 0))
                .getStatusCode()
                .value())
        .isEqualTo(404);
    assertThat(them.put(TEAMS + "/" + team + "/members/" + exec, Map.of()).getStatusCode().value())
        .isEqualTo(404);
    assertThat(them.delete(LEAVE + "/" + leave).getStatusCode().value()).isEqualTo(404);
    assertThat(
            them.post(LEAVE, Map.of("userId", exec, "startDate", day, "endDate", day))
                .getStatusCode()
                .value())
        .isEqualTo(422);
  }
}
