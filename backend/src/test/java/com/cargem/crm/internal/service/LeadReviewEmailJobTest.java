package com.cargem.crm.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.cargem.crm.api.CrmDtos;
import com.cargem.identity.api.IdentityPort;
import com.cargem.platform.api.EmailPort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;

/** The morning email about the 48-hour review (ADR-150): off by default, counts only. */
class LeadReviewEmailJobTest {

  private static final Instant NOW = Instant.parse("2026-12-29T08:00:00Z");

  private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
  private final LeadReviewService reviews = mock(LeadReviewService.class);
  private final IdentityPort identity = mock(IdentityPort.class);
  private final EmailPort email = mock(EmailPort.class);

  @BeforeEach
  void setUp() {
    when(jdbc.queryForList(any(String.class), eq(Long.class))).thenReturn(List.of(1L));
    IdentityPort.StaffMember person = new IdentityPort.StaffMember(7L, "Manager");
    when(identity.staffWithPermission(eq(1L), any())).thenReturn(List.of(person));
    when(identity.emailOf(7L, 1L)).thenReturn(Optional.of("manager@example.test"));
  }

  private LeadReviewEmailJob job(boolean enabled) {
    return new LeadReviewEmailJob(
        jdbc,
        reviews,
        identity,
        email,
        Clock.fixed(NOW, ZoneOffset.UTC),
        enabled,
        "http://crm.example.test");
  }

  private void waiting(int... hours) {
    List<CrmDtos.ReviewDueItem> due =
        java.util.Arrays.stream(hours)
            .mapToObj(
                h -> {
                  CrmDtos.ReviewDueItem item = mock(CrmDtos.ReviewDueItem.class);
                  when(item.heldSince()).thenReturn(NOW.minus(Duration.ofHours(h)));
                  return item;
                })
            .toList();
    when(reviews.dueIn(1L)).thenReturn(due);
  }

  @Test
  @DisplayName("it says how many are new and how many wait in all, and names nobody")
  void counts() {
    waiting(50, 60, 300);
    assertThat(job(true).run()).isEqualTo(1);
    ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
    verify(email)
        .sendNotice(eq("manager@example.test"), eq("Leads waiting for review"), text.capture());
    assertThat(text.getValue())
        .contains("2 leads have passed 48 hours", "3 in all", "http://crm.example.test/crm/my-day");
  }

  @Test
  @DisplayName("nothing is sent on a morning with nothing new, or while it is switched off")
  void silent() {
    waiting(100, 300);
    assertThat(job(true).run()).isZero();
    waiting(50);
    job(false).scheduledRun();
    verify(email, never()).sendNotice(any(), any(), any());
  }

  @Test
  @DisplayName("an email that cannot be sent does not stop the job")
  void failure() {
    waiting(50);
    org.mockito.Mockito.doThrow(new IllegalStateException("refused"))
        .when(email)
        .sendNotice(any(), any(), any());
    assertThat(job(true).run()).isZero();
    verify(identity).emailOf(anyLong(), anyLong());
  }
}
