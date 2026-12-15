package com.cargem.identity.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.identity.api.PlatformPermissions;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gives the first platform administrators {@code platform.admin.manage}, once (TQ-20, approved by
 * the user 2026-12-14 16:00).
 *
 * <p>The rules:
 *
 * <ul>
 *   <li><b>Once.</b> If {@code platform.admin.manage} has ever been assigned to anyone, revoked or
 *       not, nothing happens. After that, platform administrators manage each other.
 *   <li><b>Two or more.</b> Self-assignment is refused, so a single first holder could never be
 *       joined by anyone; at least two names are required.
 *   <li><b>All or nothing.</b> Every named user must exist, be {@code ACTIVE} and hold an {@code
 *       ACTIVE} membership of an active dealership. If any is not ready, nobody is assigned and the
 *       next start-up tries again.
 *   <li><b>Never a migration</b>, never a role: an assignment row per person, with a reason and no
 *       granting user, audited without a dealership (TQ-10). Each user's security version is bumped
 *       so a live session picks the change up.
 * </ul>
 *
 * <p>It creates no account. The named users are created and enrolled through ordinary user
 * administration first.
 */
@Service
public class PlatformBootstrapService {

  static final String ADMIN_CODE = PlatformPermissions.ADMIN_MANAGE;

  /**
   * Codes each initial administrator receives. {@code platform.roles.manage} is named explicitly
   * for these two people (MD-12 amendment, MD-13); it is never implied by {@code
   * platform.admin.manage}.
   */
  static final List<String> INITIAL_CODES =
      List.of(PlatformPermissions.ADMIN_MANAGE, PlatformPermissions.ROLES_MANAGE);

  static final String REASON = "Initial platform administrator, assigned once at start-up (TQ-20)";

  /** What a run did. */
  public enum Outcome {
    NOT_CONFIGURED,
    ALREADY_DONE,
    TOO_FEW,
    USER_NOT_READY,
    ASSIGNED
  }

  /** The outcome, and the usernames it concerns. */
  public record Result(Outcome outcome, List<String> usernames) {}

  private final JdbcTemplate jdbc;
  private final AuditPort audit;

  public PlatformBootstrapService(JdbcTemplate jdbc, AuditPort audit) {
    this.jdbc = jdbc;
    this.audit = audit;
  }

  @Transactional
  public Result run(String configured) {
    List<String> usernames = parse(configured);
    if (usernames.isEmpty()) {
      return new Result(Outcome.NOT_CONFIGURED, List.of());
    }

    // Serialises two instances starting at once: only one can pass the "never assigned" check.
    jdbc.queryForList(
        "SELECT code FROM platform_permissions WHERE code = ? FOR UPDATE",
        String.class,
        ADMIN_CODE);
    Integer ever =
        jdbc.queryForObject(
            "SELECT count(*) FROM platform_permission_assignments WHERE permission_code = ?",
            Integer.class,
            ADMIN_CODE);
    if (ever != null && ever > 0) {
      return new Result(Outcome.ALREADY_DONE, usernames);
    }
    if (usernames.size() < 2) {
      return new Result(Outcome.TOO_FEW, usernames);
    }

    List<Long> ids = new ArrayList<>();
    List<String> notReady = new ArrayList<>();
    for (String username : usernames) {
      List<Long> found =
          jdbc.queryForList(
              """
              SELECT u.id FROM users u
                JOIN dealership_memberships m ON m.user_id = u.id AND m.status = 'ACTIVE'
                JOIN dealerships d ON d.id = m.dealership_id AND d.active
              WHERE lower(u.username) = ? AND u.status = 'ACTIVE' AND u.deleted_at IS NULL
              """,
              Long.class,
              username);
      if (found.size() == 1) {
        ids.add(found.get(0));
      } else {
        notReady.add(username);
      }
    }
    if (!notReady.isEmpty()) {
      return new Result(Outcome.USER_NOT_READY, notReady);
    }

    for (long id : ids) {
      for (String code : INITIAL_CODES) {
        jdbc.update(
            """
            INSERT INTO platform_permission_assignments (user_id, permission_code, reason, granted_by)
            VALUES (?, ?, ?, NULL)
            """,
            id,
            code,
            REASON);
        audit.recordForActor(
            0L,
            "system:platform-bootstrap",
            AuditAction.PLATFORM_PERMISSION_ASSIGNED,
            "USER",
            id,
            code + " — " + REASON);
      }
      jdbc.update("UPDATE users SET security_version = security_version + 1 WHERE id = ?", id);
    }
    return new Result(Outcome.ASSIGNED, usernames);
  }

  private static List<String> parse(String configured) {
    if (configured == null) {
      return List.of();
    }
    Set<String> names = new LinkedHashSet<>();
    for (String part : configured.split(",")) {
      String name = part.trim().toLowerCase(Locale.ROOT);
      if (!name.isEmpty()) {
        names.add(name);
      }
    }
    return List.copyOf(names);
  }
}
