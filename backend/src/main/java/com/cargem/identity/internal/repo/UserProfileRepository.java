package com.cargem.identity.internal.repo;

import com.cargem.identity.internal.domain.UserProfile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserProfileRepository extends JpaRepository<UserProfile, Long> {}
