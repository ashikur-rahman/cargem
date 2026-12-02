package com.cargem.identity.internal.domain;

/** Account lifecycle. See docs/architecture/SECURITY_DESIGN.md §3.4. */
public enum UserStatus {
  INVITED,
  ACTIVE,
  SUSPENDED,
  DISABLED;

  public boolean canAuthenticate() {
    return this == ACTIVE;
  }

  public boolean isTerminal() {
    return this == DISABLED;
  }
}
