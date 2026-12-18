package com.cargem.identity.internal.repo;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Dealership memberships and site access (V20), read and written with explicit SQL.
 *
 * <p>These are identity-scoped tables: they are read before a dealership is in scope (sign-in, the
 * session check, start-up), so every statement names the dealership or the user explicitly rather
 * than relying on the request's scope. A user has at most one live (not {@code ENDED}) membership
 * ({@code uq_dm_one_live}).
 */
@Repository
public class MembershipRepository {

  /** The one live membership of a user, with whether its dealership is active. */
  public record LiveMembership(long dealershipId, String status, boolean dealershipActive) {

    /** Only an ACTIVE membership of an active dealership admits the user (design §2 rule 4). */
    public boolean admits() {
      return "ACTIVE".equals(status) && dealershipActive;
    }
  }

  private final JdbcTemplate jdbc;

  public MembershipRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public Optional<LiveMembership> findLive(long userId) {
    List<LiveMembership> rows =
        jdbc.query(
            """
            SELECT m.dealership_id, m.status, d.active
            FROM dealership_memberships m JOIN dealerships d ON d.id = m.dealership_id
            WHERE m.user_id = ? AND m.status <> 'ENDED'
            """,
            (rs, i) -> new LiveMembership(rs.getLong(1), rs.getString(2), rs.getBoolean(3)),
            userId);
    return rows.stream().findFirst();
  }

  /** Users with a live membership of the dealership: the people its administrators manage. */
  public Set<Long> liveUserIds(long dealershipId) {
    return Set.copyOf(
        jdbc.queryForList(
            """
            SELECT user_id FROM dealership_memberships
            WHERE dealership_id = ? AND status <> 'ENDED'
            """,
            Long.class,
            dealershipId));
  }

  /** The email of a user who is a live member of the dealership, if they have one. */
  public java.util.Optional<String> emailOf(long userId, long dealershipId) {
    return jdbc
        .query(
            """
            SELECT u.email FROM users u JOIN dealership_memberships m ON m.user_id = u.id
            WHERE u.id = ? AND m.dealership_id = ? AND m.status <> 'ENDED' AND u.email IS NOT NULL
            """,
            (rs, i) -> rs.getString(1),
            userId,
            dealershipId)
        .stream()
        .findFirst();
  }

  /** Display names of the given users who are live members of the dealership. */
  public java.util.Map<Long, String> displayNames(
      java.util.Collection<Long> userIds, long dealershipId) {
    if (userIds.isEmpty()) {
      return java.util.Map.of();
    }
    var params =
        new org.springframework.jdbc.core.namedparam.MapSqlParameterSource()
            .addValue("ids", userIds)
            .addValue("dealershipId", dealershipId);
    java.util.Map<Long, String> names = new java.util.HashMap<>();
    new org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate(jdbc)
        .query(
            """
            SELECT u.id, trim(u.first_name || ' ' || u.last_name) AS name
            FROM users u JOIN dealership_memberships m ON m.user_id = u.id
            WHERE u.id IN (:ids) AND m.dealership_id = :dealershipId AND m.status <> 'ENDED'
            """,
            params,
            rs -> {
              names.put(rs.getLong("id"), rs.getString("name"));
            });
    return names;
  }

  /** Display names of the given users who are or were members of the dealership (ADR-127). */
  public java.util.Map<Long, String> historicalNames(
      java.util.Collection<Long> userIds, long dealershipId) {
    if (userIds.isEmpty()) {
      return java.util.Map.of();
    }
    var params =
        new org.springframework.jdbc.core.namedparam.MapSqlParameterSource()
            .addValue("ids", userIds)
            .addValue("dealershipId", dealershipId);
    java.util.Map<Long, String> names = new java.util.HashMap<>();
    new org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate(jdbc)
        .query(
            """
            SELECT u.id, trim(u.first_name || ' ' || u.last_name) AS name
            FROM users u JOIN dealership_memberships m ON m.user_id = u.id
            WHERE u.id IN (:ids) AND m.dealership_id = :dealershipId
            """,
            params,
            rs -> {
              names.put(rs.getLong("id"), rs.getString("name"));
            });
    return names;
  }

  /** Active members with an active account who hold the permission in the dealership. */
  public record StaffRow(long id, String name) {}

  public List<StaffRow> staffWithPermission(long dealershipId, String permission) {
    return jdbc.query(
        """
        SELECT DISTINCT u.id, trim(u.first_name || ' ' || u.last_name) AS name
        FROM users u
          JOIN dealership_memberships m ON m.user_id = u.id AND m.dealership_id = ?
          JOIN dealerships d            ON d.id = m.dealership_id
          JOIN user_roles ur            ON ur.user_id = u.id AND ur.dealership_id = m.dealership_id
          JOIN role_permissions rp      ON rp.role_id = ur.role_id
          JOIN permissions p            ON p.id = rp.permission_id
        WHERE p.code = ? AND m.status = 'ACTIVE' AND d.active
          AND u.status = 'ACTIVE' AND u.deleted_at IS NULL
        ORDER BY name, u.id
        """,
        (rs, i) -> new StaffRow(rs.getLong("id"), rs.getString("name")),
        dealershipId,
        permission);
  }

  public boolean isLiveMember(long userId, long dealershipId) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            """
            SELECT EXISTS (SELECT 1 FROM dealership_memberships
                           WHERE user_id = ? AND dealership_id = ? AND status <> 'ENDED')
            """,
            Boolean.class,
            userId,
            dealershipId));
  }

  /** True when the user is an ACTIVE member of the dealership and their account is ACTIVE. */
  public boolean isActiveMember(long userId, long dealershipId) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            """
            SELECT EXISTS (SELECT 1 FROM dealership_memberships m JOIN users u ON u.id = m.user_id
                           WHERE m.user_id = ? AND m.dealership_id = ? AND m.status = 'ACTIVE'
                             AND u.status = 'ACTIVE' AND u.deleted_at IS NULL)
            """,
            Boolean.class,
            userId,
            dealershipId));
  }

  /**
   * Adds a member with {@code LISTED} site scope and no sites: site access is granted separately
   * and explicitly, never implied by a role (TQ-2, TQ-15).
   */
  public void create(long userId, long dealershipId, String status, Long grantedBy) {
    jdbc.update(
        """
        INSERT INTO dealership_memberships (user_id, dealership_id, status, site_scope, granted_by)
        VALUES (?, ?, ?, 'LISTED', ?)
        """,
        userId,
        dealershipId,
        status,
        grantedBy);
  }

  /**
   * Moves a live membership between {@code ACTIVE} and {@code SUSPENDED}. Never ends one: ending is
   * a separate, recorded act. Returns the number of rows changed (0 when already in that state).
   */
  public int setLiveStatus(long userId, long dealershipId, String status) {
    if (!"ACTIVE".equals(status) && !"SUSPENDED".equals(status)) {
      throw new IllegalArgumentException("Not a live membership status: " + status);
    }
    return jdbc.update(
        """
        UPDATE dealership_memberships
           SET status = ?, version = version + 1
         WHERE user_id = ? AND dealership_id = ? AND status NOT IN ('ENDED', ?)
        """,
        status,
        userId,
        dealershipId,
        status);
  }

  /** Every site of the dealership by id, with its display name (active or not, for history). */
  public java.util.Map<Long, String> siteNames(long dealershipId) {
    java.util.Map<Long, String> names = new java.util.HashMap<>();
    jdbc.query(
        "SELECT id, name FROM sites WHERE dealership_id = ?",
        rs -> {
          names.put(rs.getLong("id"), rs.getString("name"));
        },
        dealershipId);
    return names;
  }

  /**
   * The site a new record created by this user belongs to: the user's active primary site in the
   * dealership, otherwise the dealership's default site (design §3 rule 3). {@code userId} may be
   * null for a record created by a partner API client.
   */
  public long siteForNewRecords(long dealershipId, Long userId) {
    if (userId != null) {
      List<Long> primary =
          jdbc.queryForList(
              """
              SELECT us.site_id FROM user_sites us
                JOIN sites s ON s.id = us.site_id AND s.dealership_id = us.dealership_id
              WHERE us.user_id = ? AND us.dealership_id = ? AND us.is_primary
                AND us.revoked_at IS NULL AND s.active
              """,
              Long.class,
              userId,
              dealershipId);
      if (!primary.isEmpty()) {
        return primary.get(0);
      }
    }
    List<Long> fallback =
        jdbc.queryForList(
            "SELECT default_site_id FROM dealerships WHERE id = ? AND default_site_id IS NOT NULL",
            Long.class,
            dealershipId);
    if (fallback.isEmpty()) {
      throw new IllegalStateException("Dealership " + dealershipId + " has no default site");
    }
    return fallback.get(0);
  }
}
