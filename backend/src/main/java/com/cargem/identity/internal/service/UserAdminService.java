package com.cargem.identity.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.identity.api.AdminDtos;
import com.cargem.identity.api.Permissions;
import com.cargem.identity.internal.domain.Role;
import com.cargem.identity.internal.domain.UserAccount;
import com.cargem.identity.internal.domain.UserProfile;
import com.cargem.identity.internal.domain.UserRole;
import com.cargem.identity.internal.domain.UserStatus;
import com.cargem.identity.internal.repo.MembershipRepository;
import com.cargem.identity.internal.repo.RoleRepository;
import com.cargem.identity.internal.repo.UserAccountRepository;
import com.cargem.identity.internal.repo.UserProfileRepository;
import com.cargem.identity.internal.repo.UserRoleRepository;
import com.cargem.identity.internal.security.CargemPrincipal;
import com.cargem.identity.internal.security.SecurityVersionFilter;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * User administration.
 *
 * <p>Every method enforces two independent rules: the caller's permission (by annotation) and the
 * escalation rule (by {@link #assertCanGrant}). Both matter. The annotation stops an ordinary user
 * reaching the endpoint; the escalation rule stops an administrator granting themselves something
 * they were never given.
 */
@Service
public class UserAdminService {

  private final UserAccountRepository users;
  private final RoleRepository roles;
  private final UserRoleRepository userRoles;
  private final MembershipRepository memberships;
  private final UserProfileRepository profiles;
  private final PasswordEncoder encoder;
  private final SecurityVersionFilter securityVersionFilter;
  private final AuditPort audit;
  private final Clock clock;
  private final SessionRevocationService sessionRevocation;
  private final ActorDealership actorDealership;

  public UserAdminService(
      UserAccountRepository users,
      RoleRepository roles,
      UserRoleRepository userRoles,
      MembershipRepository memberships,
      UserProfileRepository profiles,
      PasswordEncoder encoder,
      SecurityVersionFilter securityVersionFilter,
      AuditPort audit,
      Clock clock,
      SessionRevocationService sessionRevocation,
      ActorDealership actorDealership) {
    this.users = users;
    this.roles = roles;
    this.userRoles = userRoles;
    this.memberships = memberships;
    this.profiles = profiles;
    this.encoder = encoder;
    this.securityVersionFilter = securityVersionFilter;
    this.audit = audit;
    this.clock = clock;
    this.sessionRevocation = sessionRevocation;
    this.actorDealership = actorDealership;
  }

  // --- Queries -------------------------------------------------------------

  @PreAuthorize("hasAuthority('" + Permissions.USERS_VIEW + "')")
  @Transactional(readOnly = true)
  public AdminDtos.PageResponse<AdminDtos.UserSummary> list(
      String query, String status, String roleCode, int page, int size) {

    // Only people with a live membership of the administrator's own dealership (V22). Another
    // dealership's staff, and former staff whose membership has ended, are not listed.
    List<UserAccount> all =
        users.findAllById(memberships.liveUserIds(dealership())).stream()
            .filter(u -> !u.isDeleted())
            .toList();

    String q = query == null ? null : query.trim().toLowerCase();
    List<UserAccount> filtered =
        all.stream()
            .filter(
                u ->
                    q == null
                        || q.isEmpty()
                        || u.getUsername().toLowerCase().contains(q)
                        || (u.getEmail() != null && u.getEmail().toLowerCase().contains(q))
                        || u.fullName().toLowerCase().contains(q))
            .filter(u -> status == null || status.isBlank() || u.getStatus().name().equals(status))
            .filter(
                u ->
                    roleCode == null
                        || roleCode.isBlank()
                        || roles.findRolesForUser(u.getId(), dealership()).stream()
                            .anyMatch(r -> r.getCode().equals(roleCode)))
            .sorted(
                java.util.Comparator.comparing(UserAccount::getLastName)
                    .thenComparing(UserAccount::getFirstName))
            .toList();

    int from = Math.min(page * size, filtered.size());
    int to = Math.min(from + size, filtered.size());

    List<AdminDtos.UserSummary> rows =
        filtered.subList(from, to).stream().map(this::toSummary).toList();

    int totalPages = size == 0 ? 0 : (int) Math.ceil((double) filtered.size() / size);
    return new AdminDtos.PageResponse<>(rows, page, size, filtered.size(), totalPages);
  }

  @PreAuthorize("hasAuthority('" + Permissions.USERS_VIEW + "')")
  @Transactional(readOnly = true)
  public AdminDtos.UserDetail detail(long userId) {
    return toDetail(requireUser(userId));
  }

  // --- Commands ------------------------------------------------------------

  @PreAuthorize("hasAuthority('" + Permissions.USERS_MANAGE + "')")
  @Transactional
  public AdminDtos.UserDetail create(AdminDtos.CreateUserRequest request) {
    String username = request.username().trim().toLowerCase();
    if (users.existsByUsernameIgnoreCase(username)) {
      throw new DomainException(ErrorCode.USERNAME_ALREADY_EXISTS);
    }

    // Email is optional contact data now, not a sign-in identity.
    String email =
        (request.email() == null || request.email().isBlank())
            ? null
            : request.email().trim().toLowerCase();
    if (email != null && users.existsByEmailIgnoreCase(email)) {
      throw new DomainException(ErrorCode.EMAIL_ALREADY_EXISTS);
    }

    List<Role> targetRoles = resolveRoles(request.roleIds());
    assertCanGrant(targetRoles);

    // A new account is INVITED with an unusable password until the invitation is accepted. Storing
    // a random hash rather than null keeps the column NOT NULL and makes accidental login
    // impossible rather than relying on status alone.
    String placeholder = encoder.encode(java.util.UUID.randomUUID().toString());
    UserAccount user =
        new UserAccount(username, email, placeholder, request.firstName(), request.lastName());
    user.setMustChangePassword(true);
    UserAccount saved = users.saveAndFlush(user);

    // The new person joins the administrator's own dealership (V22, design §2) as PENDING (MD-11):
    // nothing admits them until an administrator of this dealership activates the membership, and
    // accepting an invitation does not. Site scope is LISTED with no sites: site access is granted
    // explicitly, never implied (TQ-2, TQ-15).
    memberships.create(saved.getId(), dealership(), "PENDING", currentActorId());

    for (Role role : targetRoles) {
      userRoles.save(new UserRole(saved.getId(), dealership(), role.getId(), currentActorId()));
    }
    userRoles.flush();

    // Job title and phone are profile data, not credentials. Persisting them here rather than
    // accepting and discarding them keeps the API honest: what the form sends is what the record
    // contains.
    if (hasText(request.jobTitle()) || hasText(request.phone())) {
      UserProfile profile = UserProfile.forUser(saved.getId());
      profile.update(request.jobTitle(), request.phone(), clock.instant());
      profiles.saveAndFlush(profile);
    }

    audit.record(
        AuditAction.USER_CREATED,
        "USER",
        saved.getId(),
        null,
        null,
        Map.of(
            "username",
            username,
            "hasEmail",
            email != null,
            "roles",
            targetRoles.stream().map(Role::getCode).sorted().toList()));

    return toDetail(saved);
  }

  @PreAuthorize("hasAuthority('" + Permissions.USERS_MANAGE + "')")
  @Transactional
  public AdminDtos.UserDetail update(long userId, AdminDtos.UpdateUserRequest request) {
    UserAccount user = requireUser(userId);
    // An administrator may not edit the identity of an account that outranks their own.
    actorDealership.assertActorOutranks(userId);
    assertVersion(user, request.version());

    if (request.username() != null && !request.username().isBlank()) {
      String username = request.username().trim().toLowerCase();
      if (!username.equalsIgnoreCase(user.getUsername())
          && users.existsByUsernameIgnoreCase(username)) {
        throw new DomainException(ErrorCode.USERNAME_ALREADY_EXISTS);
      }
    }

    if (request.email() != null && !request.email().isBlank()) {
      String email = request.email().trim().toLowerCase();
      if (!email.equalsIgnoreCase(user.getEmail()) && users.existsByEmailIgnoreCase(email)) {
        throw new DomainException(ErrorCode.EMAIL_ALREADY_EXISTS);
      }
    }

    user.applyProfile(
        request.username(),
        request.firstName(),
        request.lastName(),
        request.email(),
        clock.instant());

    UserAccount saved = users.save(user);

    if (request.jobTitle() != null || request.phone() != null) {
      UserProfile profile = profiles.findById(userId).orElseGet(() -> UserProfile.forUser(userId));
      profile.update(request.jobTitle(), request.phone(), clock.instant());
      profiles.saveAndFlush(profile);
    }

    // Only field names are recorded; values may contain personal data.
    audit.record(
        AuditAction.USER_UPDATED,
        "USER",
        userId,
        null,
        null,
        Map.of("changed", changedFields(request)));

    return toDetail(saved);
  }

  @Transactional
  public AdminDtos.UserDetail changeStatus(long userId, AdminDtos.ChangeStatusRequest request) {
    requirePermission(Permissions.USERS_MANAGE);

    // Self-change is checked before the version, so a stale version cannot mask the real refusal.
    // Ordered so the most specific and most important reason wins.
    if (currentActorId() == userId) {
      throw new DomainException(ErrorCode.SELF_ROLE_CHANGE_FORBIDDEN);
    }

    UserAccount user = requireUser(userId);
    // Disabling or re-enabling an account that outranks your own is refused for the same reason as
    // seizing it, and before the version so a stale version cannot mask the refusal.
    actorDealership.assertActorOutranks(userId);
    assertVersion(user, request.version());

    UserStatus target;
    try {
      target = UserStatus.valueOf(request.status());
    } catch (IllegalArgumentException ex) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "Unknown status " + request.status());
    }

    // Losing every administrator would make the system unadministrable; there is a bootstrap
    // fallback at startup, but silently allowing it invites an outage.
    if ((target == UserStatus.SUSPENDED || target == UserStatus.DISABLED)
        && isLastActiveAdmin(user)) {
      throw new DomainException(ErrorCode.LAST_ADMIN_PROTECTED);
    }

    if ((target == UserStatus.SUSPENDED || target == UserStatus.DISABLED)
        && (request.reason() == null || request.reason().isBlank())) {
      throw new DomainException(ErrorCode.REASON_REQUIRED);
    }

    UserStatus previous = user.getStatus();
    user.changeStatus(target, clock.instant());
    UserAccount saved = users.save(user);

    // Until memberships are managed on their own, a membership follows its account (V22 interim
    // rule,
    // the same mapping V20 used): suspending or disabling the account suspends the membership, and
    // reactivating the account reactivates it. INVITED leaves it as it is.
    String membership = membershipStatusFor(target);
    boolean membershipChanged =
        membership != null && memberships.setLiveStatus(userId, dealership(), membership) > 0;

    // Revoke live sessions and invalidate the cached version so the change bites immediately.
    sessionRevocation.revokeByPrincipalName(saved.getUsername());
    securityVersionFilter.invalidate(userId);

    AuditAction action =
        switch (target) {
          case ACTIVE -> AuditAction.USER_REACTIVATED;
          case SUSPENDED -> AuditAction.USER_SUSPENDED;
          case DISABLED -> AuditAction.USER_DISABLED;
          case INVITED -> AuditAction.USER_UPDATED;
        };

    audit.record(
        action,
        "USER",
        userId,
        null,
        request.reason(),
        membershipChanged
            ? Map.of("from", previous.name(), "to", target.name(), "membership", membership)
            : Map.of("from", previous.name(), "to", target.name()));

    return toDetail(saved);
  }

  @Transactional
  public AdminDtos.UserDetail replaceRoles(long userId, AdminDtos.AssignRolesRequest request) {
    // Enforced here rather than only by an annotation on the controller, because this operation has
    // several distinct refusal reasons that each deserve their own code and audit entry.
    requirePermission(Permissions.USERS_MANAGE);

    UserAccount user = requireUser(userId);

    // Changing your own roles is the shortest path to privilege escalation: grant yourself an
    // extra role, use it, remove it. It is refused outright, not merely audited.
    if (currentActorId() == userId) {
      throw new DomainException(ErrorCode.SELF_ROLE_CHANGE_FORBIDDEN);
    }

    // You may not change the roles of an account that already outranks your own, which also stops a
    // lesser administrator stripping a higher administrator's roles (code review finding 3).
    actorDealership.assertActorOutranks(userId);

    if (request.roleIds() == null || request.roleIds().isEmpty()) {
      throw new DomainException(ErrorCode.USER_REQUIRES_ROLE);
    }

    List<Role> target = resolveRoles(request.roleIds());
    assertCanGrant(target);

    Set<String> before =
        new HashSet<>(
            roles.findRolesForUser(userId, dealership()).stream().map(Role::getCode).toList());
    Set<String> after = new HashSet<>(target.stream().map(Role::getCode).toList());

    // Removing an administrator must not remove the last one.
    if (before.contains("SYSTEM_ADMIN")
        && !after.contains("SYSTEM_ADMIN")
        && isLastActiveAdmin(user)) {
      throw new DomainException(ErrorCode.LAST_ADMIN_PROTECTED);
    }

    userRoles.deleteByUserIdInDealership(userId, dealership());
    userRoles.flush();
    for (Role role : target) {
      userRoles.save(new UserRole(userId, dealership(), role.getId(), currentActorId()));
    }
    userRoles.flush();

    // A privilege change must take effect now, not at the next sign-in.
    user.bumpSecurityVersion();
    users.save(user);
    sessionRevocation.revokeByPrincipalName(user.getUsername());
    securityVersionFilter.invalidate(userId);

    Set<String> added = new HashSet<>(after);
    added.removeAll(before);
    Set<String> removed = new HashSet<>(before);
    removed.removeAll(after);

    if (!added.isEmpty()) {
      audit.record(
          AuditAction.ROLE_ASSIGNED,
          "USER",
          userId,
          null,
          null,
          Map.of("roles", added.stream().sorted().toList()));
    }
    if (!removed.isEmpty()) {
      audit.record(
          AuditAction.ROLE_REVOKED,
          "USER",
          userId,
          null,
          null,
          Map.of("roles", removed.stream().sorted().toList()));
    }

    return toDetail(user);
  }

  // --- Rules ---------------------------------------------------------------

  /** Asserts a permission for operations that also have more specific refusal reasons. */
  private void requirePermission(String permission) {
    CargemPrincipal actor = currentActor();
    if (!actor.permissions().contains(permission)) {
      audit.record(
          AuditAction.ACCESS_DENIED,
          "PERMISSION",
          null,
          null,
          "missing " + permission,
          Map.of("required", permission));
      throw new DomainException(ErrorCode.FORBIDDEN);
    }
  }

  /**
   * The escalation rule: an actor may only grant roles whose permission set is a subset of their
   * own. A SYSTEM_ADMIN is exempt because they already hold everything.
   */
  private void assertCanGrant(List<Role> targetRoles) {
    CargemPrincipal actor = currentActor();
    if (actor.permissions().contains("*") || isSystemAdmin(actor)) {
      return;
    }
    Set<String> actorPermissions = actor.permissions();
    for (Role role : targetRoles) {
      List<String> rolePermissions = roles.findPermissionCodesForRole(role.getId());
      boolean exceeds = rolePermissions.stream().anyMatch(p -> !actorPermissions.contains(p));
      if (exceeds) {
        audit.record(
            AuditAction.ACCESS_DENIED,
            "ROLE",
            role.getId(),
            null,
            "attempted grant exceeding own permissions",
            Map.of("role", role.getCode()));
        throw new DomainException(ErrorCode.PRIVILEGE_ESCALATION);
      }
    }
  }

  private boolean isSystemAdmin(CargemPrincipal actor) {
    return roles.findRolesForUser(actor.userId(), actor.dealershipId()).stream()
        .anyMatch(r -> "SYSTEM_ADMIN".equals(r.getCode()));
  }

  private boolean isLastActiveAdmin(UserAccount candidate) {
    boolean candidateIsAdmin =
        roles.findRolesForUser(candidate.getId(), dealership()).stream()
            .anyMatch(r -> "SYSTEM_ADMIN".equals(r.getCode()));
    if (!candidateIsAdmin) {
      return false;
    }
    // Counted within the dealership: another dealership's administrator cannot administer this one.
    long activeAdmins =
        memberships.liveUserIds(dealership()).stream()
            .filter(id -> memberships.isActiveMember(id, dealership()))
            .filter(
                id ->
                    roles.findRolesForUser(id, dealership()).stream()
                        .anyMatch(r -> "SYSTEM_ADMIN".equals(r.getCode())))
            .count();
    return activeAdmins <= 1;
  }

  private List<Role> resolveRoles(List<Long> ids) {
    if (ids == null || ids.isEmpty()) {
      throw new DomainException(ErrorCode.USER_REQUIRES_ROLE);
    }
    List<Role> found = roles.findAllById(ids);
    if (found.size() != ids.size()) {
      throw new DomainException(ErrorCode.UNKNOWN_ROLE);
    }
    return found;
  }

  /**
   * A user of the administrator's own dealership. Anyone else — another dealership's staff, or a
   * former member — is "not found", so existence in another dealership is never disclosed (V22).
   */
  private UserAccount requireUser(long id) {
    return users
        .findById(id)
        .filter(u -> !u.isDeleted())
        .filter(u -> memberships.isLiveMember(u.getId(), dealership()))
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "User not found"));
  }

  private static void assertVersion(UserAccount user, Long expected) {
    if (expected != null && expected != user.getVersion()) {
      throw new DomainException(ErrorCode.VERSION_CONFLICT);
    }
  }

  private static boolean hasText(String value) {
    return value != null && !value.isBlank();
  }

  private static List<String> changedFields(AdminDtos.UpdateUserRequest request) {
    List<String> changed = new java.util.ArrayList<>();
    if (request.username() != null) changed.add("username");
    if (request.firstName() != null) changed.add("firstName");
    if (request.lastName() != null) changed.add("lastName");
    if (request.email() != null) changed.add("email");
    if (request.jobTitle() != null) changed.add("jobTitle");
    if (request.phone() != null) changed.add("phone");
    return List.copyOf(changed);
  }

  private static CargemPrincipal currentActor() {
    var auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth == null || !(auth.getPrincipal() instanceof CargemPrincipal p)) {
      throw new DomainException(ErrorCode.UNAUTHENTICATED);
    }
    return p;
  }

  /** The administrator's own dealership: every user, role and membership read here is inside it. */
  private static long dealership() {
    return currentActor().dealershipId();
  }

  private static String membershipStatusFor(UserStatus account) {
    return switch (account) {
      case ACTIVE -> "ACTIVE";
      case SUSPENDED, DISABLED -> "SUSPENDED";
      case INVITED -> null;
    };
  }

  private static long currentActorId() {
    return currentActor().userId();
  }

  // --- Mapping -------------------------------------------------------------

  private AdminDtos.UserSummary toSummary(UserAccount user) {
    return new AdminDtos.UserSummary(
        user.getId(),
        user.getPublicId().toString(),
        user.getUsername(),
        user.getEmail(),
        user.getFirstName(),
        user.getLastName(),
        user.getStatus().name(),
        roles.findRolesForUser(user.getId(), dealership()).stream()
            .map(Role::getCode)
            .sorted()
            .toList(),
        user.getLastLoginAt(),
        user.getCreatedAt());
  }

  private AdminDtos.UserDetail toDetail(UserAccount user) {
    List<Role> held = roles.findRolesForUser(user.getId(), dealership());
    UserProfile profile = profiles.findById(user.getId()).orElse(null);
    return new AdminDtos.UserDetail(
        user.getId(),
        user.getPublicId().toString(),
        user.getUsername(),
        user.getEmail(),
        user.getFirstName(),
        user.getLastName(),
        user.getStatus().name(),
        profile == null ? null : profile.getJobTitle(),
        profile == null ? null : profile.getPhone(),
        held.stream()
            .map(
                r ->
                    new AdminDtos.RoleSummary(
                        r.getId(),
                        r.getCode(),
                        r.getName(),
                        r.getDescription(),
                        r.isSystem(),
                        roles.findPermissionCodesForRole(r.getId()).size()))
            .toList(),
        user.getLastLoginAt(),
        user.getCreatedAt(),
        user.getUpdatedAt(),
        user.isMustChangePassword(),
        user.isTotpEnrolled(),
        memberships
            .findLive(user.getId())
            .map(MembershipRepository.LiveMembership::status)
            .orElse(null),
        user.getVersion());
  }
}
