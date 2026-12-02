package com.cargem.identity.internal.repo;

import com.cargem.identity.internal.domain.Permission;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PermissionRepository extends JpaRepository<Permission, Long> {

  Optional<Permission> findByCode(String code);

  List<Permission> findAllByOrderByModuleAscCodeAsc();
}
