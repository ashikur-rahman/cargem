package com.cargem.identity.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Optional profile data kept out of the authentication table.
 *
 * <p>Job title and phone are administrative attributes, not credentials: keeping them separate
 * means the login query never touches them and a future HR module can extend the profile without
 * widening the authentication surface.
 */
@Entity
@Table(name = "user_profiles")
public class UserProfile {

  @Id
  @Column(name = "user_id", nullable = false)
  private Long userId;

  @Column(name = "job_title", length = 120)
  private String jobTitle;

  @Column(name = "phone", length = 40)
  private String phone;

  @Column(name = "employee_reference", length = 40)
  private String employeeReference;

  @Column(name = "notes")
  private String notes;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt = Instant.now();

  protected UserProfile() {
    // for JPA
  }

  public static UserProfile forUser(Long userId) {
    UserProfile profile = new UserProfile();
    profile.userId = userId;
    return profile;
  }

  /** Null means "leave unchanged"; a blank string clears the field. */
  public void update(String newJobTitle, String newPhone, Instant now) {
    if (newJobTitle != null) {
      this.jobTitle = newJobTitle.isBlank() ? null : newJobTitle.trim();
    }
    if (newPhone != null) {
      this.phone = newPhone.isBlank() ? null : newPhone.trim();
    }
    this.updatedAt = now;
  }

  public Long getUserId() {
    return userId;
  }

  public String getJobTitle() {
    return jobTitle;
  }

  public String getPhone() {
    return phone;
  }

  public String getEmployeeReference() {
    return employeeReference;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
