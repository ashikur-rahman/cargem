package com.cargem.identity.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

/** Request and response shapes for user and role administration (API_SPECIFICATION §2.2). */
public final class AdminDtos {

  // --- Users ---------------------------------------------------------------

  /** A user as shown in a list. Never includes anything credential-related. */
  public record UserSummary(
      long id,
      String publicId,
      String username,
      String email,
      String firstName,
      String lastName,
      String status,
      List<String> roles,
      Instant lastLoginAt,
      Instant createdAt) {}

  public record UserDetail(
      long id,
      String publicId,
      String username,
      String email,
      String firstName,
      String lastName,
      String status,
      String jobTitle,
      String phone,
      List<RoleSummary> roles,
      Instant lastLoginAt,
      Instant createdAt,
      Instant updatedAt,
      boolean mustChangePassword,
      /** Whether a second factor is enrolled. Never the secret itself. */
      boolean totpEnrolled,
      /**
       * The live dealership membership: PENDING (awaiting activation, MD-11), ACTIVE or SUSPENDED.
       */
      String membershipStatus,
      long version) {}

  /**
   * Username is the sign-in identity and is required. Email is optional contact data — a staff
   * member may have no personal address, and must still be creatable, usable and recoverable.
   */
  public record CreateUserRequest(
      @NotBlank
          @Pattern(
              regexp = "^[A-Za-z0-9._-]{3,64}$",
              message = "3–64 characters: letters, digits, dot, underscore or hyphen")
          String username,
      @Email @Size(max = 254) String email,
      @NotBlank @Size(max = 80) String firstName,
      @NotBlank @Size(max = 80) String lastName,
      @Size(max = 120) String jobTitle,
      @Size(max = 40) String phone,
      @NotNull @Size(min = 1, message = "at least one role is required") List<Long> roleIds) {}

  public record UpdateUserRequest(
      @Pattern(
              regexp = "^[A-Za-z0-9._-]{3,64}$",
              message = "3–64 characters: letters, digits, dot, underscore or hyphen")
          String username,
      @Size(max = 80) String firstName,
      @Size(max = 80) String lastName,
      @Email @Size(max = 254) String email,
      @Size(max = 120) String jobTitle,
      @Size(max = 40) String phone,
      @NotNull Long version) {}

  public record ChangeStatusRequest(
      @NotBlank String status, @Size(max = 255) String reason, @NotNull Long version) {}

  public record AssignRolesRequest(@NotNull List<Long> roleIds) {}

  // --- Roles ---------------------------------------------------------------

  public record RoleSummary(
      long id, String code, String name, String description, boolean system, int permissionCount) {}

  public record RoleDetail(
      long id,
      String code,
      String name,
      String description,
      boolean system,
      int userCount,
      List<String> permissions) {}

  public record PermissionSummary(
      String code, String module, String description, boolean dangerous) {}

  public record UpdateRolePermissionsRequest(@NotNull List<String> permissionCodes) {}

  public record CreateRoleRequest(
      @NotBlank @Size(min = 3, max = 64) String code,
      @NotBlank @Size(max = 120) String name,
      @Size(max = 255) String description,
      @NotNull List<String> permissionCodes) {}

  // --- Pagination ----------------------------------------------------------

  public record PageResponse<T>(List<T> data, int page, int size, long total, int totalPages) {

    public static <T> PageResponse<T> of(org.springframework.data.domain.Page<T> page) {
      return new PageResponse<>(
          page.getContent(),
          page.getNumber(),
          page.getSize(),
          page.getTotalElements(),
          page.getTotalPages());
    }
  }

  private AdminDtos() {}
}
