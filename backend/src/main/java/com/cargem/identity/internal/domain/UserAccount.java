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

  /**
   * The sign-in identity. Mandatory, lowercase, never an address (the database enforces both). It
   * is the principal name, so sessions and revocation are keyed on it rather than on an address an
   * employee may not have.
   */
  @Column(name = "username", nullable = false, columnDefinition = "citext")
  private String username;

  /** Optional contact data. A staff member may have no personal address at all. */
  @Column(name = "email", columnDefinition = "citext")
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

  /**
   * When an administrator-issued temporary credential stops working. Null on a normal password.
   * Cleared the moment the user sets their own.
   */
  @Column(name = "password_expires_at")
  private Instant passwordExpiresAt;

  /**
   * Base32 TOTP secret. Present before enrolment is confirmed; never returned after confirmation.
   */
  @Column(name = "totp_secret", length = 64)
  private String totpSecret;

  /** Set once the user has proved possession of the authenticator. */
  @Column(name = "totp_enrolled_at")
  private Instant totpEnrolledAt;

  @Column(name = "totp_required", nullable = false)
  private boolean totpRequired = true;

  /** Last accepted time step, so a code cannot be replayed inside its window. */
  @Column(name = "totp_last_step")
  private Long totpLastStep;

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

  public UserAccount(
      String username, String email, String passwordHash, String firstName, String lastName) {
    this.username = username.trim().toLowerCase();
    this.email = (email == null || email.isBlank()) ? null : email.trim().toLowerCase();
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

  /**
   * Update editable profile fields. Null arguments mean "leave unchanged".
   *
   * <p>Changing the username changes the principal name, so it bumps the security version and
   * forces every established session to be re-authenticated — exactly as changing an address used
   * to.
   */
  public void applyProfile(
      String newUsername, String newFirstName, String newLastName, String newEmail, Instant now) {
    if (newUsername != null && !newUsername.isBlank()) {
      String normalised = newUsername.trim().toLowerCase();
      if (!normalised.equals(this.username)) {
        this.username = normalised;
        bumpSecurityVersion();
      }
    }
    if (newFirstName != null && !newFirstName.isBlank()) {
      this.firstName = newFirstName.trim();
    }
    if (newLastName != null && !newLastName.isBlank()) {
      this.lastName = newLastName.trim();
    }
    if (newEmail != null) {
      String normalised = newEmail.isBlank() ? null : newEmail.trim().toLowerCase();
      if (!java.util.Objects.equals(normalised, this.email)) {
        this.email = normalised;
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
    // A temporary credential is spent by the change: it cannot be reused and it no longer expires.
    this.passwordExpiresAt = null;
    bumpSecurityVersion();
    touch(now);
  }

  // --- Temporary credentials and second factor -----------------------------

  public boolean isPasswordExpired(Instant now) {
    return passwordExpiresAt != null && !passwordExpiresAt.isAfter(now);
  }

  /**
   * Issues a temporary credential. It is single-use ({@code mustChangePassword}), it expires, and
   * it cannot be replayed because replacing it bumps the security version.
   */
  public void issueTemporaryPassword(String hash, Instant expiresAt, Instant now) {
    this.passwordHash = hash;
    this.mustChangePassword = true;
    this.passwordExpiresAt = expiresAt;
    this.failedAttempts = 0;
    this.lockedUntil = null;
    bumpSecurityVersion();
    touch(now);
  }

  public boolean isTotpEnrolled() {
    return totpSecret != null && totpEnrolledAt != null;
  }

  /** Starts enrolment: stores the secret but does not trust it until a code proves possession. */
  public void beginTotpEnrolment(String base32Secret, Instant now) {
    this.totpSecret = base32Secret;
    this.totpEnrolledAt = null;
    this.totpLastStep = null;
    touch(now);
  }

  /**
   * Confirms enrolment. The supplied step is recorded so the code cannot be replayed at sign-in.
   */
  public void confirmTotpEnrolment(long acceptedStep, Instant now) {
    this.totpEnrolledAt = now;
    this.totpLastStep = acceptedStep;
    bumpSecurityVersion();
    touch(now);
  }

  /**
   * Removes the second factor after an administrator-authorised reset. The user is left unenrolled
   * and the restricted-session rule forces re-enrolment at the next sign-in.
   */
  public void resetTotp(Instant now) {
    this.totpSecret = null;
    this.totpEnrolledAt = null;
    this.totpLastStep = null;
    bumpSecurityVersion();
    touch(now);
  }

  public void recordTotpStep(long step, Instant now) {
    this.totpLastStep = step;
    touch(now);
  }

  public void setTotpRequired(boolean required, Instant now) {
    this.totpRequired = required;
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
    // The username is a real person's company handle and the sign-in identity, so it must not
    // remain
    // on an erased row. It becomes a unique tombstone keyed on the surrogate id. Login lookups
    // exclude
    // deleted rows, so the tombstone is never resolvable; the unique constraint is satisfied.
    this.username = ("deleted-" + id).toLowerCase();
    this.email = null;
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

  public String getUsername() {
    return username;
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

  public Instant getPasswordExpiresAt() {
    return passwordExpiresAt;
  }

  public String getTotpSecret() {
    return totpSecret;
  }

  public Instant getTotpEnrolledAt() {
    return totpEnrolledAt;
  }

  public boolean isTotpRequired() {
    return totpRequired;
  }

  public Long getTotpLastStep() {
    return totpLastStep;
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
