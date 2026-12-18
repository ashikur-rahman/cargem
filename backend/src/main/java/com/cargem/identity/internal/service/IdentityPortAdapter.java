package com.cargem.identity.internal.service;

import com.cargem.identity.api.IdentityPort;
import com.cargem.identity.internal.domain.Role;
import com.cargem.identity.internal.repo.MembershipRepository;
import com.cargem.identity.internal.repo.RoleRepository;
import com.cargem.identity.internal.security.CargemPrincipal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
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
  private final MembershipRepository memberships;

  public IdentityPortAdapter(RoleRepository roles, MembershipRepository memberships) {
    this.roles = roles;
    this.memberships = memberships;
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
            principal.dealershipId(),
            roles.findRolesForUser(principal.userId(), principal.dealershipId()).stream()
                .map(Role::getCode)
                .collect(Collectors.toUnmodifiableSet()),
            principal.permissions(),
            principal.status()));
  }

  @Override
  @Transactional(readOnly = true)
  public Set<String> permissionsOf(long userId) {
    return dealershipOf(userId)
        .map(d -> Set.copyOf(roles.findPermissionCodesForUser(userId, d)))
        .orElse(Set.of());
  }

  @Override
  @Transactional(readOnly = true)
  public Set<String> rolesOf(long userId) {
    return dealershipOf(userId)
        .map(
            d ->
                roles.findRolesForUser(userId, d).stream()
                    .map(Role::getCode)
                    .collect(Collectors.toUnmodifiableSet()))
        .orElse(Set.of());
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<Long> dealershipOf(long userId) {
    return memberships.findLive(userId).map(MembershipRepository.LiveMembership::dealershipId);
  }

  @Override
  @Transactional(readOnly = true)
  public boolean isMemberOf(long userId, long dealershipId) {
    return memberships.isLiveMember(userId, dealershipId);
  }

  @Override
  @Transactional(readOnly = true)
  public long siteForNewRecords(long dealershipId, Long userId) {
    return memberships.siteForNewRecords(dealershipId, userId);
  }

  @Override
  @Transactional(readOnly = true)
  public Map<Long, String> siteNames(long dealershipId) {
    return memberships.siteNames(dealershipId);
  }

  @Override
  @Transactional(readOnly = true)
  public java.util.Optional<String> emailOf(long userId, long dealershipId) {
    return memberships.emailOf(userId, dealershipId);
  }

  @Override
  public Map<Long, String> displayNames(Collection<Long> userIds, long dealershipId) {
    return memberships.displayNames(userIds, dealershipId);
  }

  @Override
  @Transactional(readOnly = true)
  public Map<Long, String> historicalNames(Collection<Long> userIds, long dealershipId) {
    return memberships.historicalNames(userIds, dealershipId);
  }

  @Override
  @Transactional(readOnly = true)
  public List<StaffMember> staffWithPermission(long dealershipId, String permission) {
    return memberships.staffWithPermission(dealershipId, permission).stream()
        .map(row -> new StaffMember(row.id(), row.name()))
        .toList();
  }
}
