package com.hirecraft.repository;

import com.hirecraft.entity.ResumeEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResumeRepository extends JpaRepository<ResumeEntity, String> {
    List<ResumeEntity> findAllByUserIdOrderByUpdatedAtDesc(String userId);
    Optional<ResumeEntity> findByIdAndUserId(String id, String userId);
    long countByUserId(String userId);
}
