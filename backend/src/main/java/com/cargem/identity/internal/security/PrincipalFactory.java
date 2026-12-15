package com.cargem.identity.internal.security;

import com.cargem.identity.internal.domain.UserAccount;
import com.cargem.identity.internal.repo.MembershipRepository;
import com.cargem.identity.internal.repo.RoleRepository;
import com.cargem.platform.api.tenancy.DealershipScoped;
import java.util.HashSet;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Builds the session principal. The one place that decides which dealership a session belongs to
 * and which permissions it carries (V22, design §2 and §4.2), so sign-in and every later reload
 * agree.
 */
@Component
public class PrincipalFactory {

  private final MembershipRepository memberships;
  private final RoleRepository roles;

  public PrincipalFactory(MembershipRepository memberships, RoleRepository roles) {
    this.memberships = memberships;
    this.roles = roles;
  }

  /**
   * The dealership is the user's one live membership. Permissions come only from roles held in that
   * dealership while the membership is ACTIVE; with no admitting membership the principal carries
   * no permission and is not enabled.
   */
  public CargemPrincipal build(UserAccount user, String restriction) {
    var membership = memberships.findLive(user.getId());
    long dealershipId =
        membership
            .map(MembershipRepository.LiveMembership::dealershipId)
            .orElse(DealershipScoped.NO_DEALERSHIP);
    boolean admitted = membership.map(MembershipRepository.LiveMembership::admits).orElse(false);
    Set<String> permissions = new HashSet<>();
    if (admitted) {
      permissions.addAll(roles.findPermissionCodesForUser(user.getId(), dealershipId));
      // Platform codes are namespaced "platform." and can never collide with a dealership code
      // (ck_permissions_not_platform), so one set serves both kinds of check.
      permissions.addAll(roles.findActivePlatformPermissionCodes(user.getId()));
    }
    return new CargemPrincipal(
        user.getId(),
        user.getPublicId().toString(),
        user.getUsername(),
        user.getEmail(),
        user.getPasswordHash(),
        user.getFirstName(),
        user.getLastName(),
        user.getStatus().name(),
        dealershipId,
        admitted,
        user.getSecurityVersion(),
        permissions,
        restriction);
  }
}
