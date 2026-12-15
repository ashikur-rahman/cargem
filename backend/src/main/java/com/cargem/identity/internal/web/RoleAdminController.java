package com.cargem.identity.internal.web;

import com.cargem.identity.api.AdminDtos;
import com.cargem.identity.api.Permissions;
import com.cargem.identity.api.PlatformPermissions;
import com.cargem.identity.internal.service.RoleAdminService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Roles and the permission catalog (EP-ROLE-001 … EP-PERM-001). */
@RestController
@RequestMapping("/api/v1")
public class RoleAdminController {

  private final RoleAdminService service;

  public RoleAdminController(RoleAdminService service) {
    this.service = service;
  }

  @GetMapping("/roles")
  @PreAuthorize("hasAuthority('" + Permissions.ROLES_VIEW + "')")
  public List<AdminDtos.RoleSummary> list() {
    return service.list();
  }

  @GetMapping("/roles/{id}")
  @PreAuthorize("hasAuthority('" + Permissions.ROLES_VIEW + "')")
  public AdminDtos.RoleDetail detail(@PathVariable long id) {
    return service.detail(id);
  }

  /**
   * Role definitions are shared by every dealership, so changing one is a platform act (MD-12): it
   * needs {@code platform.roles.manage}, never the dealership's {@code roles.manage}.
   */
  @PutMapping("/roles/{id}/permissions")
  @PreAuthorize("hasAuthority('" + PlatformPermissions.ROLES_MANAGE + "')")
  public AdminDtos.RoleDetail replacePermissions(
      @PathVariable long id, @Valid @RequestBody AdminDtos.UpdateRolePermissionsRequest request) {
    return service.replacePermissions(id, request);
  }

  /**
   * Refused for everyone (MD-12): creating a shared role was not approved, including for holders of
   * {@code platform.roles.manage}. Kept as a route so the refusal is explicit and tested.
   */
  @PostMapping("/roles")
  @PreAuthorize("denyAll()")
  public ResponseEntity<AdminDtos.RoleDetail> create(
      @Valid @RequestBody AdminDtos.CreateRoleRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
  }

  /**
   * Deletes a custom role. Refused for a system role, and refused while the role is still assigned
   * to any user; each refusal carries its own code.
   */
  @DeleteMapping("/roles/{id}")
  @PreAuthorize("hasAuthority('" + PlatformPermissions.ROLES_MANAGE + "')")
  public ResponseEntity<Void> delete(@PathVariable long id) {
    service.delete(id);
    return ResponseEntity.noContent().build();
  }

  /**
   * The catalog is read-only. There is deliberately no create, update or delete endpoint: a
   * permission that can be minted at runtime is a permission that can be used to escalate.
   */
  @GetMapping("/permissions")
  @PreAuthorize("hasAuthority('" + Permissions.ROLES_VIEW + "')")
  public List<AdminDtos.PermissionSummary> catalog() {
    return service.catalog();
  }
}
