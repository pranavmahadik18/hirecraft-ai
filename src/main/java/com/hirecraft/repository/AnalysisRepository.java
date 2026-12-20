package com.hirecraft.repository;

import com.hirecraft.entity.AnalysisEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AnalysisRepository extends JpaRepository<AnalysisEntity, String> {
    List<AnalysisEntity> findAllByUserIdOrderByCreatedAtDesc(String userId);
    Optional<AnalysisEntity> findByIdAndUserId(String id, String userId);
    Optional<AnalysisEntity> findFirstByUserIdOrderByCreatedAtDesc(String userId);
}
