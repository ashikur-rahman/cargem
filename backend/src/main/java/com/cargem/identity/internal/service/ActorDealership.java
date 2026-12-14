package com.cargem.identity.internal.service;

import com.cargem.identity.internal.domain.UserAccount;
import com.cargem.identity.internal.repo.MembershipRepository;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import com.cargem.platform.api.tenancy.DealershipScoped;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Keeps an administrator's action on another account inside the administrator's own dealership
 * (V22). A user of another dealership is reported exactly like a user that does not exist, so the
 * refusal says nothing about them.
 */
@Component
class ActorDealership {

  private final MembershipRepository memberships;

  ActorDealership(MembershipRepository memberships) {
    this.memberships = memberships;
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
}
