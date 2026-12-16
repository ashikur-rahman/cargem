package com.cargem.crm.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.crm.api.TeamDtos;
import com.cargem.identity.api.IdentityPort;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sales teams (ADR-110, EP-TEAM-001…005). Every query names the caller's dealership. A sales
 * executive is in at most one team, so a won lead is credited to one team.
 */
@Service
public class TeamService {

  private final JdbcTemplate jdbc;
  private final IdentityPort identity;
  private final SalesStaff staff;
  private final AuditPort audit;

  public TeamService(JdbcTemplate jdbc, IdentityPort identity, SalesStaff staff, AuditPort audit) {
    this.jdbc = jdbc;
    this.identity = identity;
    this.staff = staff;
    this.audit = audit;
  }

  private long dealership() {
    return identity.currentUser().orElseThrow().dealershipId();
  }

  @Transactional(readOnly = true)
  public TeamDtos.Teams list() {
    long d = dealership();
    Map<Long, String> names = new HashMap<>();
    List<IdentityPort.StaffMember> executives = staff.executives(d);
    executives.forEach(s -> names.put(s.id(), s.name()));
    Map<Long, List<TeamDtos.Member>> members = new HashMap<>();
    Map<Long, Long> teamOf = new HashMap<>();
    jdbc.query(
        "SELECT team_id, user_id FROM team_members WHERE dealership_id = ?",
        rs -> {
          long team = rs.getLong(1);
          long user = rs.getLong(2);
          teamOf.put(user, team);
          members
              .computeIfAbsent(team, t -> new ArrayList<>())
              .add(new TeamDtos.Member(user, names.getOrDefault(user, null)));
        },
        d);
    // A member who no longer works leads keeps their row; name them all the same.
    List<Long> unnamed =
        members.values().stream()
            .flatMap(List::stream)
            .filter(m -> m.name() == null)
            .map(TeamDtos.Member::userId)
            .toList();
    Map<Long, String> others = unnamed.isEmpty() ? Map.of() : identity.displayNames(unnamed, d);
    List<TeamDtos.Team> teams =
        jdbc.query(
            "SELECT id, name, is_active, version FROM teams WHERE dealership_id = ?"
                + " ORDER BY is_active DESC, name",
            (rs, i) -> {
              long id = rs.getLong("id");
              List<TeamDtos.Member> list =
                  members.getOrDefault(id, List.of()).stream()
                      .map(
                          m ->
                              m.name() != null
                                  ? m
                                  : new TeamDtos.Member(
                                      m.userId(),
                                      others.getOrDefault(m.userId(), "User " + m.userId())))
                      .sorted(Comparator.comparing(TeamDtos.Member::name))
                      .toList();
              return new TeamDtos.Team(
                  id,
                  rs.getString("name"),
                  rs.getBoolean("is_active"),
                  rs.getLong("version"),
                  list);
            },
            d);
    List<TeamDtos.Executive> people =
        executives.stream()
            .map(s -> new TeamDtos.Executive(s.id(), s.name(), teamOf.get(s.id())))
            .sorted(Comparator.comparing(TeamDtos.Executive::name))
            .toList();
    return new TeamDtos.Teams(teams, people);
  }

  @Transactional
  public TeamDtos.Teams create(TeamDtos.CreateTeam body) {
    long d = dealership();
    String name = cleanName(body.name());
    requireFreeName(d, name, null);
    String code = codeFor(d, name);
    Long id =
        jdbc.queryForObject(
            "INSERT INTO teams (dealership_id, code, name) VALUES (?, ?, ?) RETURNING id",
            Long.class,
            d,
            code,
            name);
    audit.record(AuditAction.TEAM_CREATED, "TEAM", id);
    return list();
  }

  @Transactional
  public TeamDtos.Teams update(long id, TeamDtos.UpdateTeam body) {
    long d = dealership();
    Long version = lockTeam(d, id);
    if (!version.equals(body.version())) {
      throw new DomainException(ErrorCode.VERSION_CONFLICT);
    }
    Map<String, Object> changed = new LinkedHashMap<>();
    if (body.name() != null) {
      String name = cleanName(body.name());
      requireFreeName(d, name, id);
      jdbc.update("UPDATE teams SET name = ? WHERE id = ? AND dealership_id = ?", name, id, d);
      changed.put("name", true);
    }
    if (body.active() != null) {
      jdbc.update(
          "UPDATE teams SET is_active = ? WHERE id = ? AND dealership_id = ?",
          body.active(),
          id,
          d);
      changed.put("active", body.active());
    }
    jdbc.update("UPDATE teams SET version = version + 1 WHERE id = ? AND dealership_id = ?", id, d);
    audit.record(AuditAction.TEAM_CHANGED, "TEAM", id, null, null, changed);
    return list();
  }

  @Transactional
  public TeamDtos.Teams addMember(long id, long userId) {
    long d = dealership();
    lockTeam(d, id);
    Boolean active =
        jdbc.queryForObject(
            "SELECT is_active FROM teams WHERE id = ? AND dealership_id = ?", Boolean.class, id, d);
    if (!Boolean.TRUE.equals(active)) {
      throw invalid("This team is switched off");
    }
    if (staff.executives(d).stream().noneMatch(s -> s.id() == userId)) {
      throw invalid("Only a sales executive can be in a team");
    }
    // One team each: leaving the old team is part of joining the new one.
    jdbc.update(
        "DELETE FROM team_members WHERE dealership_id = ? AND user_id = ? AND team_id <> ?",
        d,
        userId,
        id);
    int added =
        jdbc.update(
            "INSERT INTO team_members (team_id, user_id, dealership_id) VALUES (?, ?, ?)"
                + " ON CONFLICT (team_id, user_id) DO NOTHING",
            id,
            userId,
            d);
    if (added > 0) {
      audit.record(AuditAction.TEAM_MEMBER_ADDED, "TEAM", id, null, null, Map.of("userId", userId));
    }
    return list();
  }

  @Transactional
  public TeamDtos.Teams removeMember(long id, long userId) {
    long d = dealership();
    lockTeam(d, id);
    int removed =
        jdbc.update(
            "DELETE FROM team_members WHERE team_id = ? AND user_id = ? AND dealership_id = ?",
            id,
            userId,
            d);
    if (removed == 0) {
      throw new DomainException(ErrorCode.NOT_FOUND);
    }
    audit.record(AuditAction.TEAM_MEMBER_REMOVED, "TEAM", id, null, null, Map.of("userId", userId));
    return list();
  }

  private Long lockTeam(long d, long id) {
    List<Long> v =
        jdbc.queryForList(
            "SELECT version FROM teams WHERE id = ? AND dealership_id = ? FOR UPDATE",
            Long.class,
            id,
            d);
    if (v.isEmpty()) {
      throw new DomainException(ErrorCode.NOT_FOUND);
    }
    return v.get(0);
  }

  private void requireFreeName(long d, String name, Long except) {
    Integer taken =
        jdbc.queryForObject(
            "SELECT count(*) FROM teams WHERE dealership_id = ? AND lower(name) = lower(?)"
                + " AND id <> coalesce(?, -1)",
            Integer.class,
            d,
            name,
            except);
    if (taken != null && taken > 0) {
      throw invalid("There is already a team with this name");
    }
  }

  /** A stable code from the name, made unique within the dealership. */
  private String codeFor(long d, String name) {
    String base =
        name.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_").replaceAll("^_|_$", "");
    if (base.isEmpty()) {
      base = "TEAM";
    }
    base = base.length() > 28 ? base.substring(0, 28) : base;
    String code = base;
    for (int n = 2; ; n++) {
      Integer used =
          jdbc.queryForObject(
              "SELECT count(*) FROM teams WHERE dealership_id = ? AND code = ?",
              Integer.class,
              d,
              code);
      if (used == null || used == 0) {
        return code;
      }
      code = base + "_" + n;
    }
  }

  private static String cleanName(String raw) {
    String name = raw == null ? "" : raw.trim().replaceAll("\\s+", " ");
    if (name.isEmpty() || name.length() > 120) {
      throw invalid("A team needs a name of up to 120 characters");
    }
    return name;
  }

  private static DomainException invalid(String message) {
    return new DomainException(ErrorCode.VALIDATION_FAILED, message);
  }
}
