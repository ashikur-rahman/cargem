package com.cargem.identity.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * A staff account. Entities are never returned from controllers; the service layer maps them to
 * DTOs so that password hashes and status flags cannot leak to the client.
 */
@Entity
@Table(name = "users")
public class UserAccount {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "public_id", nullable = false, updatable = false)
  private UUID publicId = UUID.randomUUID();

  @Column(name = "email", nullable = false, columnDefinition = "citext")
  private String email;

  @Column(name = "password_hash", nullable = false)
  private String passwordHash;

  @Column(name = "first_name", nullable = false, length = 80)
  private String firstName;

  @Column(name = "last_name", nullable = false, length = 80)
  private String lastName;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 16)
  private UserStatus status = UserStatus.INVITED;

  @Column(name = "failed_attempts", nullable = false)
  private short failedAttempts;

  @Column(name = "locked_until")
  private Instant lockedUntil;

  @Column(name = "last_login_at")
  private Instant lastLoginAt;

  @JdbcTypeCode(SqlTypes.INET)
  @Column(name = "last_login_ip", columnDefinition = "inet")
  private String lastLoginIp;

  /** Bumped on any privilege or credential change; stale sessions are rejected. */
  @Column(name = "security_version", nullable = false)
  private long securityVersion = 1L;

  @Column(name = "must_change_password", nullable = false)
  private boolean mustChangePassword;

  @Column(name = "deleted_at")
  private Instant deletedAt;

  @Version
  @Column(name = "version", nullable = false)
  private long version;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt = Instant.now();

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt = Instant.now();

  protected UserAccount() {
    // for JPA
  }

  public UserAccount(String email, String passwordHash, String firstName, String lastName) {
    this.email = email;
    this.passwordHash = passwordHash;
    this.firstName = firstName;
    this.lastName = lastName;
  }

  // --- Queries -------------------------------------------------------------

  public boolean isLocked(Instant now) {
    return lockedUntil != null && lockedUntil.isAfter(now);
  }

  public boolean isDeleted() {
    return deletedAt != null;
  }

  public String fullName() {
    return firstName + " " + lastName;
  }

  /** Normalised for storage and comparison; the column is CITEXT so case is irrelevant. */
  public String normalisedEmail() {
    return email == null ? null : email.trim().toLowerCase();
  }

  // --- Commands ------------------------------------------------------------

  /** Update editable profile fields. Null arguments mean "leave unchanged". */
  public void applyProfile(String newFirstName, String newLastName, String newEmail, Instant now) {
    if (newFirstName != null && !newFirstName.isBlank()) {
      this.firstName = newFirstName.trim();
    }
    if (newLastName != null && !newLastName.isBlank()) {
      this.lastName = newLastName.trim();
    }
    if (newEmail != null && !newEmail.isBlank()) {
      String normalised = newEmail.trim().toLowerCase();
      if (!normalised.equalsIgnoreCase(this.email)) {
        this.email = normalised;
        // A changed sign-in identity invalidates any established session.
        bumpSecurityVersion();
      }
    }
    touch(now);
  }

  public void registerFailedLogin(int maxFailures, Instant now, int lockoutMinutes) {
    this.failedAttempts = (short) (this.failedAttempts + 1);
    if (this.failedAttempts >= maxFailures) {
      this.lockedUntil = now.plusSeconds(lockoutMinutes * 60L);
      this.failedAttempts = 0;
    }
    touch(now);
  }

  public void registerSuccessfulLogin(Instant now, String ip) {
    this.failedAttempts = 0;
    this.lockedUntil = null;
    this.lastLoginAt = now;
    this.lastLoginIp = ip;
    touch(now);
  }

  public void changePassword(String newHash, Instant now) {
    this.passwordHash = newHash;
    this.mustChangePassword = false;
    bumpSecurityVersion();
    touch(now);
  }

  public void changeStatus(UserStatus newStatus, Instant now) {
    this.status = newStatus;
    this.failedAttempts = 0;
    this.lockedUntil = null;
    bumpSecurityVersion();
    touch(now);
  }

  public void bumpSecurityVersion() {
    this.securityVersion = this.securityVersion + 1;
  }

  public void anonymise(Instant now) {
    this.email = "deleted+" + id + "@invalid";
    this.firstName = "Deleted";
    this.lastName = "User";
    this.deletedAt = now;
    this.status = UserStatus.DISABLED;
    bumpSecurityVersion();
    touch(now);
  }

  private void touch(Instant now) {
    this.updatedAt = now;
  }

  // --- Accessors -----------------------------------------------------------

  public Long getId() {
    return id;
  }

  public UUID getPublicId() {
    return publicId;
  }

  public String getEmail() {
    return email;
  }

  public String getPasswordHash() {
    return passwordHash;
  }

  public String getFirstName() {
    return firstName;
  }

  public String getLastName() {
    return lastName;
  }

  public UserStatus getStatus() {
    return status;
  }

  public short getFailedAttempts() {
    return failedAttempts;
  }

  public Instant getLockedUntil() {
    return lockedUntil;
  }

  public Instant getLastLoginAt() {
    return lastLoginAt;
  }

  public long getSecurityVersion() {
    return securityVersion;
  }

  public boolean isMustChangePassword() {
    return mustChangePassword;
  }

  public void setMustChangePassword(boolean value) {
    this.mustChangePassword = value;
  }

  public Instant getDeletedAt() {
    return deletedAt;
  }

  public long getVersion() {
    return version;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
