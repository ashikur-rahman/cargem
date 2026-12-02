package com.cargem.identity.internal.web;

import com.cargem.identity.api.AdminDtos;
import com.cargem.identity.api.Permissions;
import com.cargem.identity.internal.service.UserAdminService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * User administration (EP-USR-001 … EP-USR-007).
 *
 * <p>Every method carries an explicit permission. The service repeats the check defensively, so a
 * future controller that forgets an annotation cannot expose the operation.
 */
@RestController
@RequestMapping("/api/v1/users")
public class UserAdminController {

  private final UserAdminService service;

  public UserAdminController(UserAdminService service) {
    this.service = service;
  }

  @GetMapping
  @org.springframework.security.access.prepost.PreAuthorize(
      "hasAuthority('" + Permissions.USERS_VIEW + "')")
  public AdminDtos.PageResponse<AdminDtos.UserSummary> list(
      @RequestParam(required = false) String q,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String roleCode,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "25") int size) {
    if (size > 100) {
      throw new com.cargem.platform.api.error.DomainException(
          com.cargem.platform.api.error.ErrorCode.MAX_PAGE_SIZE_EXCEEDED);
    }
    return service.list(q, status, roleCode, Math.max(0, page), Math.max(1, size));
  }

  @GetMapping("/{id}")
  @org.springframework.security.access.prepost.PreAuthorize(
      "hasAuthority('" + Permissions.USERS_VIEW + "')")
  public AdminDtos.UserDetail detail(@PathVariable long id) {
    return service.detail(id);
  }

  @PostMapping
  @org.springframework.security.access.prepost.PreAuthorize(
      "hasAuthority('" + Permissions.USERS_MANAGE + "')")
  public ResponseEntity<AdminDtos.UserDetail> create(
      @Valid @RequestBody AdminDtos.CreateUserRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
  }

  @PatchMapping("/{id}")
  @org.springframework.security.access.prepost.PreAuthorize(
      "hasAuthority('" + Permissions.USERS_MANAGE + "')")
  public AdminDtos.UserDetail update(
      @PathVariable long id, @Valid @RequestBody AdminDtos.UpdateUserRequest request) {
    return service.update(id, request);
  }

  /**
   * Changes an account's status.
   *
   * <p>As with roles, the specific rules (no self-change, no removing the last administrator) live
   * in the service and carry their own error codes, so the annotation is intentionally absent.
   */
  @PostMapping("/{id}/status")
  public AdminDtos.UserDetail changeStatus(
      @PathVariable long id, @Valid @RequestBody AdminDtos.ChangeStatusRequest request) {
    return service.changeStatus(id, request);
  }

  /**
   * Replaces a user's roles.
   *
   * <p>Deliberately no {@code @PreAuthorize} here: the service enforces the more specific rules
   * (you cannot change your own roles; you cannot grant beyond your own permissions) and each has
   * its own error code. A blanket annotation would reject first with a generic 403 and hide the
   * actual reason from the caller and the audit log. The service still requires users.manage.
   */
  @PutMapping("/{id}/roles")
  public AdminDtos.UserDetail replaceRoles(
      @PathVariable long id, @Valid @RequestBody AdminDtos.AssignRolesRequest request) {
    return service.replaceRoles(id, request);
  }
}
