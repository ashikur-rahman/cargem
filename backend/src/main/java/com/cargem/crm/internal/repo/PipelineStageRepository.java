package com.cargem.crm.internal.repo;

import com.cargem.crm.internal.domain.PipelineStage;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PipelineStageRepository extends JpaRepository<PipelineStage, Long> {

  List<PipelineStage> findByBoardAndActiveTrueOrderByPositionAsc(String board);

  Optional<PipelineStage> findByBoardAndCode(String board, String code);
}
