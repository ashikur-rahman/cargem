package com.cargem.identity.api;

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
