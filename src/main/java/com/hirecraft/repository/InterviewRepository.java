package com.hirecraft.repository;

import com.hirecraft.entity.InterviewEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InterviewRepository extends JpaRepository<InterviewEntity, String> {
    Optional<InterviewEntity> findByIdAndUserId(String id, String userId);
    List<InterviewEntity> findAllByUserIdOrderByCreatedAtDesc(String userId);
    long countByUserIdAndStatus(String userId, String status);
    Optional<InterviewEntity> findFirstByUserIdAndStatusOrderByUpdatedAtDesc(String userId, String status);
}
