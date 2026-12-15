package com.cargem.identity.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.identity.api.AdminDtos;
import com.cargem.identity.api.Permissions;
import com.cargem.identity.api.PlatformPermissions;
import com.cargem.identity.internal.domain.Permission;
import com.cargem.identity.internal.domain.Role;
import com.cargem.identity.internal.domain.RolePermission;
import com.cargem.identity.internal.repo.PermissionRepository;
import com.cargem.identity.internal.repo.RolePermissionRepository;
import com.cargem.identity.internal.repo.RoleRepository;
import com.cargem.identity.internal.repo.UserAccountRepository;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Role and permission administration.
 *
 * <p>Two invariants hold absolutely: the `SYSTEM_ADMIN` role's grants are immutable, and an actor
 * can only grant permissions they hold themselves. Without the second, `roles.manage` would be
 * equivalent to root.
 */
@Service
public class RoleAdminService {

  private final RoleRepository roles;
  private final PermissionRepository permissions;
  private final RolePermissionRepository rolePermissions;
  private final UserRoleRepository userRoles;
  private final UserAccountRepository users;
  private final SessionRevocationService sessionRevocation;
  private final SecurityVersionFilter securityVersionFilter;
  private final AuditPort audit;
  private final Clock clock;

  public RoleAdminService(
      RoleRepository roles,
      PermissionRepository permissions,
      RolePermissionRepository rolePermissions,
      UserRoleRepository userRoles,
      UserAccountRepository users,
      SessionRevocationService sessionRevocation,
      SecurityVersionFilter securityVersionFilter,
      AuditPort audit,
      Clock clock) {
    this.roles = roles;
    this.permissions = permissions;
    this.rolePermissions = rolePermissions;
    this.userRoles = userRoles;
    this.users = users;
    this.sessionRevocation = sessionRevocation;
    this.securityVersionFilter = securityVersionFilter;
    this.audit = audit;
    this.clock = clock;
  }

  // --- Queries -------------------------------------------------------------

  @PreAuthorize("hasAuthority('" + Permissions.ROLES_VIEW + "')")
  @Transactional(readOnly = true)
  public List<AdminDtos.RoleSummary> list() {
    return roles.findAll().stream()
        .sorted(java.util.Comparator.comparing(Role::getCode))
        .map(
            r ->
                new AdminDtos.RoleSummary(
                    r.getId(),
                    r.getCode(),
                    r.getName(),
                    r.getDescription(),
                    r.isSystem(),
                    roles.findPermissionCodesForRole(r.getId()).size()))
        .toList();
  }

  @PreAuthorize("hasAuthority('" + Permissions.ROLES_VIEW + "')")
  @Transactional(readOnly = true)
  public AdminDtos.RoleDetail detail(long roleId) {
    Role role =
        roles
            .findById(roleId)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Role not found"));
    return new AdminDtos.RoleDetail(
        role.getId(),
        role.getCode(),
        role.getName(),
        role.getDescription(),
        role.isSystem(),
        // Holders in the viewer's own dealership only: another dealership's staff are not
        // disclosed.
        (int) roles.countUsersWithRole(roleId, currentActor().dealershipId()),
        roles.findPermissionCodesForRole(roleId));
  }

  @PreAuthorize("hasAuthority('" + Permissions.ROLES_VIEW + "')")
  @Transactional(readOnly = true)
  public List<AdminDtos.PermissionSummary> catalog() {
    return permissions.findAllByOrderByModuleAscCodeAsc().stream()
        .map(
            p ->
                new AdminDtos.PermissionSummary(
                    p.getCode(), p.getModule(), p.getDescription(), p.isDangerous()))
        .toList();
  }

  // --- Commands ------------------------------------------------------------

  @PreAuthorize("hasAuthority('" + PlatformPermissions.ROLES_MANAGE + "')")
  @Transactional
  public AdminDtos.RoleDetail replacePermissions(
      long roleId, AdminDtos.UpdateRolePermissionsRequest request) {

    Role role =
        roles
            .findById(roleId)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Role not found"));

    // The superuser role is deliberately frozen: if it could be edited, an administrator could
    // strip it and lock everyone out, or a less privileged actor could quietly expand it.
    if (role.isSystem()) {
      throw new DomainException(ErrorCode.SYSTEM_ROLE_IMMUTABLE);
    }

    List<Permission> target = resolvePermissions(request.permissionCodes());
    assertCanGrant(target);

    Set<String> before = new HashSet<>(roles.findPermissionCodesForRole(roleId));
    Set<String> after = new HashSet<>(target.stream().map(Permission::getCode).toList());

    rolePermissions.deleteByRoleId(roleId);
    rolePermissions.flush();
    for (Permission permission : target) {
      rolePermissions.save(new RolePermission(roleId, permission.getId()));
    }
    rolePermissions.flush();

    // Every holder of this role loses or gains authority at once, so their sessions must go.
    List<Long> holderIds = userRoles.findUserIdsByRoleId(roleId);
    for (Long holderId : holderIds) {
      users
          .findById(holderId)
          .ifPresent(
              u -> {
                u.bumpSecurityVersion();
                users.save(u);
                sessionRevocation.revokeByPrincipalName(u.getUsername());
              });
      securityVersionFilter.invalidate(holderId);
    }

    Set<String> added = new HashSet<>(after);
    added.removeAll(before);
    Set<String> removed = new HashSet<>(before);
    removed.removeAll(after);

    audit.record(
        AuditAction.ROLE_PERMISSIONS_CHANGED,
        "ROLE",
        roleId,
        null,
        null,
        Map.of(
            "role", role.getCode(),
            "added", added.stream().sorted().toList(),
            "removed", removed.stream().sorted().toList()));

    return detail(roleId);
  }

  @PreAuthorize("denyAll()")
  @Transactional
  public AdminDtos.RoleDetail create(AdminDtos.CreateRoleRequest request) {
    String code = request.code().trim().toUpperCase().replace(' ', '_');
    if (roles.findByCode(code).isPresent()) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "A role with this code already exists");
    }
    if (!code.matches("^[A-Z][A-Z0-9_]{2,63}$")) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "Role code must be upper snake case, 3-64 characters");
    }

    List<Permission> target = resolvePermissions(request.permissionCodes());
    assertCanGrant(target);

    Role saved =
        roles.saveAndFlush(
            Role.createCustom(
                code, request.name(), request.description() == null ? "" : request.description()));

    for (Permission permission : target) {
      rolePermissions.save(new RolePermission(saved.getId(), permission.getId()));
    }
    rolePermissions.flush();

    audit.record(
        AuditAction.ROLE_CREATED,
        "ROLE",
        saved.getId(),
        null,
        null,
        Map.of(
            "role",
            code,
            "permissions",
            target.stream().map(Permission::getCode).sorted().toList()));

    return detail(saved.getId());
  }

  /**
   * Deletes a custom role that nobody holds (EP-ROLE-005).
   *
   * <p>Refused for a system role, and refused while it is still assigned. A role is configuration,
   * not business history, so deletion is allowed here — unlike business records, which are retired
   * rather than erased (ADR-068). The refusal order matters: a system role is refused on its nature
   * even if it happens to have no holders.
   */
  @PreAuthorize("hasAuthority('" + PlatformPermissions.ROLES_MANAGE + "')")
  @Transactional
  public void delete(long roleId) {
    Role role =
        roles
            .findById(roleId)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Role not found"));

    if (role.isSystem()) {
      throw new DomainException(ErrorCode.SYSTEM_ROLE_IMMUTABLE);
    }
    if (!userRoles.findUserIdsByRoleId(roleId).isEmpty()) {
      throw new DomainException(ErrorCode.ROLE_IN_USE);
    }

    rolePermissions.deleteByRoleId(roleId);
    rolePermissions.flush();
    roles.delete(role);
    roles.flush();

    audit.record(
        AuditAction.ROLE_DELETED, "ROLE", roleId, null, null, Map.of("role", role.getCode()));
  }

  // --- Rules ---------------------------------------------------------------

  private List<Permission> resolvePermissions(List<String> codes) {
    if (codes == null) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "permissionCodes is required");
    }
    List<Permission> found =
        permissions.findAll().stream().filter(p -> codes.contains(p.getCode())).toList();
    if (found.size() != new HashSet<>(codes).size()) {
      Set<String> known = new HashSet<>(found.stream().map(Permission::getCode).toList());
      List<String> unknown = codes.stream().filter(c -> !known.contains(c)).sorted().toList();
      throw new DomainException(
          ErrorCode.UNKNOWN_PERMISSION, "Unknown permission codes: " + unknown);
    }
    return found;
  }

  private void assertCanGrant(List<Permission> target) {
    CargemPrincipal actor = currentActor();
    if (isSystemAdmin(actor)) {
      return;
    }
    Set<String> held = actor.permissions();
    boolean exceeds = target.stream().anyMatch(p -> !held.contains(p.getCode()));
    if (exceeds) {
      audit.record(
          AuditAction.ACCESS_DENIED,
          "PERMISSION",
          null,
          null,
          "attempted permission grant exceeding own permissions",
          Map.of("requested", target.stream().map(Permission::getCode).sorted().toList()));
      throw new DomainException(ErrorCode.PRIVILEGE_ESCALATION);
    }
  }

  private boolean isSystemAdmin(CargemPrincipal actor) {
    return roles.findRolesForUser(actor.userId(), actor.dealershipId()).stream()
        .anyMatch(r -> "SYSTEM_ADMIN".equals(r.getCode()));
  }

  private static CargemPrincipal currentActor() {
    var auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth == null || !(auth.getPrincipal() instanceof CargemPrincipal p)) {
      throw new DomainException(ErrorCode.UNAUTHENTICATED);
    }
    return p;
  }
}
