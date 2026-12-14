package com.cargem.identity.internal.security;

import com.cargem.platform.api.tenancy.DealershipScoped;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * The authenticated principal stored in the session.
 *
 * <p>Authorities are the raw permission codes, so {@code hasAuthority('inventory.view')} works
 * directly. The {@code securityVersion} is what a filter compares against the database to revoke a
 * session whose user has since changed role or status.
 *
 * <p>Since V22 the principal belongs to exactly one dealership: the user's one live membership,
 * fixed at sign-in (design §2 rule 3). Its permissions are those of the roles held <em>in that
 * dealership</em>, and it is the only source of the dealership every query runs in (ADR-096).
 */
public class CargemPrincipal implements UserDetails, DealershipScoped {

  private final long userId;
  private final String publicId;
  private final String username;
  private final String email;
  private final String passwordHash;
  private final String firstName;
  private final String lastName;
  private final String status;
  private final long dealershipId;
  private final boolean enabled;
  private final long securityVersion;
  private final Set<String> permissions;

  /**
   * Null, or one of {@link RestrictionPolicy#MUST_CHANGE_PASSWORD} / {@link
   * RestrictionPolicy#MUST_ENROL_TOTP}.
   */
  private final String restriction;

  /**
   * @param dealershipId the user's live membership, or {@link DealershipScoped#NO_DEALERSHIP}
   * @param admitted true only when that membership is ACTIVE in an active dealership
   */
  public CargemPrincipal(
      long userId,
      String publicId,
      String username,
      String email,
      String passwordHash,
      String firstName,
      String lastName,
      String status,
      long dealershipId,
      boolean admitted,
      long securityVersion,
      Set<String> permissions,
      String restriction) {
    this.userId = userId;
    this.publicId = publicId;
    this.username = username;
    this.email = email;
    this.passwordHash = passwordHash;
    this.firstName = firstName;
    this.lastName = lastName;
    this.status = status;
    this.dealershipId = dealershipId;
    this.enabled = "ACTIVE".equals(status) && admitted;
    this.securityVersion = securityVersion;
    this.permissions = Set.copyOf(permissions);
    this.restriction = restriction;
  }

  @Override
  public long dealershipId() {
    return dealershipId;
  }

  public String restriction() {
    return restriction;
  }

  public long userId() {
    return userId;
  }

  public String publicId() {
    return publicId;
  }

  public String username() {
    return username;
  }

  /** Nullable: an employee may have no personal address. Never use this as a key. */
  public String email() {
    return email;
  }

  public String firstName() {
    return firstName;
  }

  public String lastName() {
    return lastName;
  }

  public String status() {
    return status;
  }

  public long securityVersion() {
    return securityVersion;
  }

  public Set<String> permissions() {
    return permissions;
  }

  @Override
  public Collection<? extends GrantedAuthority> getAuthorities() {
    // A restricted session carries a marker authority as well as whatever it holds. The marker is
    // what
    // RestrictedSessionFilter checks; the permission set is untouched so that clearing the
    // restriction
    // needs no re-grant.
    java.util.List<GrantedAuthority> authorities = new java.util.ArrayList<>();
    permissions.stream().map(SimpleGrantedAuthority::new).forEach(authorities::add);
    if (restriction != null) {
      authorities.add(new SimpleGrantedAuthority(restriction));
    }
    return List.copyOf(authorities);
  }

  @Override
  public String getPassword() {
    return passwordHash;
  }

  @Override
  public String getUsername() {
    return username;
  }

  @Override
  public boolean isAccountNonExpired() {
    return true;
  }

  @Override
  public boolean isAccountNonLocked() {
    return true;
  }

  @Override
  public boolean isCredentialsNonExpired() {
    return true;
  }

  @Override
  public boolean isEnabled() {
    return enabled;
  }

  /** Authorities as a sorted list, for deterministic tests and API output. */
  public List<String> sortedPermissions() {
    return permissions.stream().sorted().toList();
  }
}
