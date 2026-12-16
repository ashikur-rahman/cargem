package com.cargem.crm.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/** Sales teams and staff leave (ADR-110, EP-TEAM, EP-LEAVE). */
public final class TeamDtos {

  private TeamDtos() {}

  public record Member(long userId, String name) {}

  public record Team(long id, String name, boolean active, long version, List<Member> members) {}

  /** A sales executive who can be in a team; {@code teamId} is null when in none. */
  public record Executive(long userId, String name, Long teamId) {}

  /** EP-TEAM-001. */
  public record Teams(List<Team> teams, List<Executive> executives) {}

  /** EP-TEAM-002. */
  public record CreateTeam(@NotBlank @Size(max = 120) String name) {}

  /** EP-TEAM-003. */
  public record UpdateTeam(@Size(max = 120) String name, Boolean active, @NotNull Long version) {}

  public record Leave(
      long id, long userId, String name, LocalDate startDate, LocalDate endDate, boolean current) {}

  /** EP-LEAVE-001. */
  public record LeaveList(List<Leave> leave, List<Member> executives) {}

  /** EP-LEAVE-002. */
  public record AddLeave(
      @NotNull Long userId, @NotNull LocalDate startDate, @NotNull LocalDate endDate) {}

  /** EP-LEAVE-005. */
  public record AddMyLeave(@NotNull LocalDate startDate, @NotNull LocalDate endDate) {}
}
