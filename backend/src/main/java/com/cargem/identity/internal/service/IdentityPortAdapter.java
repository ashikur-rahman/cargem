package com.cargem.identity.internal.service;

import com.cargem.identity.api.IdentityPort;
import com.cargem.identity.internal.domain.Role;
import com.cargem.identity.internal.repo.RoleRepository;
import com.cargem.identity.internal.security.CargemPrincipal;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The implementation of {@link IdentityPort}, so other modules can ask who is acting without
 * importing identity internals.
 *
 * <p>The current user's permissions are the ones carried by the session principal — the same set
 * {@code @PreAuthorize} evaluates — so a service decision can never disagree with the endpoint
 * guard. {@code SecurityVersionFilter} already revokes a session whose grants have changed.
 */
@Service
public class IdentityPortAdapter implements IdentityPort {

  private final RoleRepository roles;

  public IdentityPortAdapter(RoleRepository roles) {
    this.roles = roles;
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<CurrentUser> currentUser() {
    var authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null
        || !(authentication.getPrincipal() instanceof CargemPrincipal principal)) {
      return Optional.empty();
    }
    return Optional.of(
        new CurrentUser(
            principal.userId(),
            principal.publicId(),
            principal.email(),
            principal.firstName(),
            principal.lastName(),
            rolesOf(principal.userId()),
            principal.permissions(),
            principal.status()));
  }

  @Override
  @Transactional(readOnly = true)
  public Set<String> permissionsOf(long userId) {
    return Set.copyOf(roles.findPermissionCodesForUser(userId));
  }

  @Override
  @Transactional(readOnly = true)
  public Set<String> rolesOf(long userId) {
    return roles.findRolesForUser(userId).stream()
        .map(Role::getCode)
        .collect(Collectors.toUnmodifiableSet());
  }
}
