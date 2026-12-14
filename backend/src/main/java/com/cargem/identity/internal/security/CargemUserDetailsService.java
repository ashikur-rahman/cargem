package com.cargem.identity.internal.security;

import com.cargem.identity.internal.domain.UserAccount;
import com.cargem.identity.internal.repo.UserAccountRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Loads the principal and its permissions from the database. Authorities are never cached in the
 * session beyond the login itself; {@link SecurityVersionFilter} invalidates the session as soon as
 * the underlying user changes. The dealership and its permissions are decided by {@link
 * PrincipalFactory}.
 */
@Service
public class CargemUserDetailsService implements UserDetailsService {

  private final UserAccountRepository users;
  private final PrincipalFactory principals;

  public CargemUserDetailsService(UserAccountRepository users, PrincipalFactory principals) {
    this.users = users;
    this.principals = principals;
  }

  @Override
  @Transactional(readOnly = true)
  public UserDetails loadUserByUsername(String identifier) throws UsernameNotFoundException {
    UserAccount user =
        users
            .findByLoginIdentifier(identifier)
            .orElseThrow(() -> new UsernameNotFoundException("no such user"));
    return principals.build(user, null);
  }

  @Transactional(readOnly = true)
  public CargemPrincipal loadById(long userId) {
    UserAccount user =
        users.findById(userId).orElseThrow(() -> new UsernameNotFoundException("no such user"));
    return principals.build(user, null);
  }
}
