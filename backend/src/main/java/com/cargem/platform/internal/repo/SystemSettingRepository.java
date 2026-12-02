package com.cargem.platform.internal.repo;

import com.cargem.platform.internal.domain.SystemSetting;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SystemSettingRepository extends JpaRepository<SystemSetting, String> {

  List<SystemSetting> findAllByOrderByCategoryAscKeyAsc();

  List<SystemSetting> findByPendingApprovalTrueOrderByDecisionRefAscKeyAsc();
}
