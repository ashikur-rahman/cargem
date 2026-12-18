package com.cargem.identity.api;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The identity module's contract with the rest of the application.
 *
 * <p>Other modules never import {@code com.cargem.identity.internal..}. They depend on this
 * interface, which is annotated as a named interface for Spring Modulith and enforced by ArchUnit.
 *
 * <p>Since V22 a user belongs to one dealership, and roles, permissions and membership are answered
 * for that dealership only (design §2, §4.2).
 */
public interface IdentityPort {

  /** The authenticated actor for the current request, or empty when unauthenticated. */
  Optional<CurrentUser> currentUser();

  /**
   * Permission codes a user holds in their own dealership, resolved live from the database (never
   * from a client). Empty unless that membership is ACTIVE.
   */
  Set<String> permissionsOf(long userId);

  /** Roles assigned to a user in their own dealership. */
  Set<String> rolesOf(long userId);

  /** The dealership of the user's one live (not ended) membership, if any. */
  Optional<Long> dealershipOf(long userId);

  /**
   * True when the user is a member of the dealership (a membership that has not ended). A record of
   * one dealership is never assigned to anyone else (V22).
   */
  boolean isMemberOf(long userId, long dealershipId);

  /**
   * The site a new record belongs to: the creating user's primary site in the dealership, otherwise
   * the dealership's default site (design §3 rule 3). {@code userId} is null for a partner client.
   */
  long siteForNewRecords(long dealershipId, Long userId);

  /** The dealership's sites by id, with their names, including inactive ones (for history). */
  Map<Long, String> siteNames(long dealershipId);

  /**
   * "First Last" for each of the given users who is a member of the dealership (membership not
   * ended). Anyone else is left out, so a name never crosses dealerships.
   */
  Map<Long, String> displayNames(Collection<Long> userIds, long dealershipId);

  /**
   * "First Last" for each of the given users who is or ever was a member of the dealership,
   * including people who have left: history such as chat messages keeps its author's name
   * (ADR-127). Anyone never in the dealership is left out.
   */
  Map<Long, String> historicalNames(Collection<Long> userIds, long dealershipId);

  /**
   * The stored email of a live member of the dealership, read now rather than from the session, so
   * a lead email always goes from the sender's current address (ADR-085, CRM-R-102).
   */
  java.util.Optional<String> emailOf(long userId, long dealershipId);

  /**
   * Active members of the dealership whose active account holds the permission there, sorted by
   * name: for example the people a lead can be assigned to.
   */
  List<StaffMember> staffWithPermission(long dealershipId, String permission);

  /** A colleague as other modules may show them: an id and a display name, nothing else. */
  record StaffMember(long id, String name) {}

  /** A minimal, safe projection of the signed-in user. */
  record CurrentUser(
      long id,
      String publicId,
      String email,
      String firstName,
      String lastName,
      long dealershipId,
      Set<String> roles,
      Set<String> permissions,
      String status) {}
}
