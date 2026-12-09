package com.cargem.identity.internal.security;

import com.cargem.identity.internal.domain.UserAccount;
import com.cargem.identity.internal.repo.RoleRepository;
import com.cargem.identity.internal.repo.UserAccountRepository;
import java.util.Set;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Loads the principal and its permissions from the database. Authorities are never cached in the
 * session beyond the login itself; {@link SecurityVersionFilter} invalidates the session as soon as
 * the underlying user changes.
 */
@Service
public class CargemUserDetailsService implements UserDetailsService {

  private final UserAccountRepository users;
  private final RoleRepository roles;

  public CargemUserDetailsService(UserAccountRepository users, RoleRepository roles) {
    this.users = users;
    this.roles = roles;
  }

  @Override
  @Transactional(readOnly = true)
  public UserDetails loadUserByUsername(String identifier) throws UsernameNotFoundException {
    UserAccount user =
        users
            .findByLoginIdentifier(identifier)
            .orElseThrow(() -> new UsernameNotFoundException("no such user"));
    return toPrincipal(user);
  }

  @Transactional(readOnly = true)
  public CargemPrincipal loadById(long userId) {
    UserAccount user =
        users.findById(userId).orElseThrow(() -> new UsernameNotFoundException("no such user"));
    return toPrincipal(user);
  }

  private CargemPrincipal toPrincipal(UserAccount user) {
    Set<String> permissions = Set.copyOf(roles.findPermissionCodesForUser(user.getId()));
    return new CargemPrincipal(
        user.getId(),
        user.getPublicId().toString(),
        user.getUsername(),
        user.getEmail(),
        user.getPasswordHash(),
        user.getFirstName(),
        user.getLastName(),
        user.getStatus().name(),
        user.getSecurityVersion(),
        permissions);
  }
}
