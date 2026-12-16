package com.cargem.crm.internal.service;

import com.cargem.identity.api.IdentityPort;
import com.cargem.identity.api.Permissions;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Who counts as a sales executive: works leads and does not distribute them, by capability, never
 * by role name (ADR-103). Shared by automatic assignment, teams and leave (ADR-110).
 */
@Component
public class SalesStaff {

  private final IdentityPort identity;

  public SalesStaff(IdentityPort identity) {
    this.identity = identity;
  }

  public List<IdentityPort.StaffMember> executives(long dealership) {
    Set<Long> distributors = new HashSet<>();
    identity
        .staffWithPermission(dealership, Permissions.CRM_ASSIGN_LEAD)
        .forEach(s -> distributors.add(s.id()));
    return identity.staffWithPermission(dealership, Permissions.CRM_MOVE_LEAD).stream()
        .filter(s -> !distributors.contains(s.id()))
        .toList();
  }
}
