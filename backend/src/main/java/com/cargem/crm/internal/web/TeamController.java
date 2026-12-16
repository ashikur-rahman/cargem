package com.cargem.crm.internal.web;

import com.cargem.crm.api.TeamDtos;
import com.cargem.crm.internal.service.LeaveService;
import com.cargem.crm.internal.service.TeamService;
import com.cargem.identity.api.Permissions;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Sales teams and staff leave (ADR-110, EP-TEAM-001…005, EP-LEAVE-001…006). Teams and other
 * people's leave need {@code crm.assign_lead}; a person's own leave needs only to be signed in, and
 * the service never lets it reach anyone else's.
 */
@RestController
@RequestMapping("/api/v1/crm")
public class TeamController {

  private static final String ASSIGN = "hasAuthority('" + Permissions.CRM_ASSIGN_LEAD + "')";

  private final TeamService teams;
  private final LeaveService leave;

  public TeamController(TeamService teams, LeaveService leave) {
    this.teams = teams;
    this.leave = leave;
  }

  @GetMapping("/teams")
  @PreAuthorize(ASSIGN)
  public TeamDtos.Teams teams() {
    return teams.list();
  }

  @PostMapping("/teams")
  @PreAuthorize(ASSIGN)
  public TeamDtos.Teams createTeam(@Valid @RequestBody TeamDtos.CreateTeam body) {
    return teams.create(body);
  }

  @PatchMapping("/teams/{id}")
  @PreAuthorize(ASSIGN)
  public TeamDtos.Teams updateTeam(
      @PathVariable long id, @Valid @RequestBody TeamDtos.UpdateTeam body) {
    return teams.update(id, body);
  }

  @PutMapping("/teams/{id}/members/{userId}")
  @PreAuthorize(ASSIGN)
  public TeamDtos.Teams addMember(@PathVariable long id, @PathVariable long userId) {
    return teams.addMember(id, userId);
  }

  @DeleteMapping("/teams/{id}/members/{userId}")
  @PreAuthorize(ASSIGN)
  public TeamDtos.Teams removeMember(@PathVariable long id, @PathVariable long userId) {
    return teams.removeMember(id, userId);
  }

  @GetMapping("/leave")
  @PreAuthorize(ASSIGN)
  public TeamDtos.LeaveList leave() {
    return leave.all();
  }

  @PostMapping("/leave")
  @PreAuthorize(ASSIGN)
  public TeamDtos.LeaveList addLeave(@Valid @RequestBody TeamDtos.AddLeave body) {
    return leave.add(body);
  }

  @DeleteMapping("/leave/{id}")
  @PreAuthorize(ASSIGN)
  public TeamDtos.LeaveList cancelLeave(@PathVariable long id) {
    return leave.cancel(id);
  }

  @GetMapping("/leave/mine")
  @PreAuthorize("isAuthenticated()")
  public List<TeamDtos.Leave> myLeave() {
    return leave.mine();
  }

  @PostMapping("/leave/mine")
  @PreAuthorize("isAuthenticated()")
  public List<TeamDtos.Leave> addMyLeave(@Valid @RequestBody TeamDtos.AddMyLeave body) {
    return leave.addMine(body);
  }

  @DeleteMapping("/leave/mine/{id}")
  @PreAuthorize("isAuthenticated()")
  public List<TeamDtos.Leave> cancelMyLeave(@PathVariable long id) {
    return leave.cancelMine(id);
  }
}
