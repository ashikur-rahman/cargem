package com.cargem.identity.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.identity.internal.domain.UserAccount;
import com.cargem.identity.internal.repo.MembershipRepository;
import com.cargem.identity.internal.repo.RoleRepository;
import com.cargem.identity.internal.security.CargemPrincipal;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import com.cargem.platform.api.tenancy.DealershipScoped;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Keeps an administrator's action on another account inside the administrator's own dealership
 * (V22) and inside their own rank: an administrator may never act on an account that holds a
 * permission they do not hold themselves (code review finding 3, December 2026). A user of another
 * dealership is reported exactly like a user that does not exist, so the refusal says nothing about
 * them.
 */
@Component
class ActorDealership {

  private final MembershipRepository memberships;
  private final RoleRepository roles;
  private final AuditPort audit;

  ActorDealership(MembershipRepository memberships, RoleRepository roles, AuditPort audit) {
    this.memberships = memberships;
    this.roles = roles;
    this.audit = audit;
  }

  /** The signed-in administrator's dealership, or {@code NO_DEALERSHIP}. */
  static long current() {
    var auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth != null && auth.getPrincipal() instanceof DealershipScoped scoped) {
      return scoped.dealershipId();
    }
    return DealershipScoped.NO_DEALERSHIP;
  }

  /** Refuses a target that is not a live member of the administrator's dealership. */
  UserAccount requireTarget(UserAccount target) {
    if (!memberships.isLiveMember(target.getId(), current())) {
      throw new DomainException(ErrorCode.NOT_FOUND, "User not found");
    }
    return target;
  }

  /**
   * Refuses a target that is outside the administrator's dealership (as {@link #requireTarget}) or
   * above their rank (as {@link #assertActorOutranks}). This is the guard for every action that can
   * seize or disrupt an account — issuing a temporary password, resetting the second factor — so a
   * holder of {@code users.manage} can never take over an account with more power than their own.
   */
  UserAccount requireManageable(UserAccount target) {
    UserAccount scoped = requireTarget(target);
    assertActorOutranks(scoped.getId());
    return scoped;
  }

  /**
   * Fails when the target user holds any permission the signed-in administrator does not. The
   * target's powers are the permissions of the roles they hold in this dealership plus any platform
   * powers, assembled exactly as a session is (see {@code PrincipalFactory}), so a plain dealership
   * administrator cannot act on a platform administrator. A holder of the {@code "*"}
   * super-permission outranks everyone. A target with no active powers (for example one still
   * PENDING) is below every administrator, so activating a new member is unaffected.
   */
  void assertActorOutranks(long targetUserId) {
    Set<String> actorPermissions = actorPermissions();
    if (actorPermissions.contains("*")) {
      return;
    }
    long dealership = current();
    Set<String> targetPermissions =
        new HashSet<>(roles.findPermissionCodesForUser(targetUserId, dealership));
    targetPermissions.addAll(roles.findActivePlatformPermissionCodes(targetUserId));
    for (String permission : targetPermissions) {
      if (!actorPermissions.contains(permission)) {
        audit.record(
            AuditAction.ACCESS_DENIED,
            "USER",
            targetUserId,
            null,
            "attempted action on an account holding a permission the actor does not hold",
            Map.of("permission", permission));
        throw new DomainException(ErrorCode.PRIVILEGE_ESCALATION);
      }
    }
  }

  /** The signed-in administrator's own permissions, as fixed in their session at sign-in. */
  private static Set<String> actorPermissions() {
    var auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth != null && auth.getPrincipal() instanceof CargemPrincipal principal) {
      return principal.permissions();
    }
    return Set.of();
  }
}
