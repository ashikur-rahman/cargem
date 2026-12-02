package com.cargem.identity.api;

import java.util.Set;

/**
 * The identity module's contract with the rest of the application.
 *
 * <p>Other modules never import {@code com.cargem.identity.internal..}. They depend on this
 * interface, which is annotated as a named interface for Spring Modulith and enforced by ArchUnit.
 */
public interface IdentityPort {

  /** The authenticated actor for the current request, or empty when unauthenticated. */
  java.util.Optional<CurrentUser> currentUser();

  /** Permission codes held by a user, resolved live from the database (never from a client). */
  Set<String> permissionsOf(long userId);

  /** Roles held by a user. */
  Set<String> rolesOf(long userId);

  /** A minimal, safe projection of the signed-in user. */
  record CurrentUser(
      long id,
      String publicId,
      String email,
      String firstName,
      String lastName,
      Set<String> roles,
      Set<String> permissions,
      String status) {}
}
