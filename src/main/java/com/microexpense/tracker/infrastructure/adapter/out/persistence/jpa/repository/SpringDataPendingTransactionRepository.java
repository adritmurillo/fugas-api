package com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.repository;

import com.microexpense.tracker.domain.model.PendingTransactionStatus;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity.PendingTransactionJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SpringDataPendingTransactionRepository extends JpaRepository<PendingTransactionJpaEntity, String> {

    List<PendingTransactionJpaEntity> findAllByUserIdAndStatusOrderByCreatedAtDesc(
            String userId,
            PendingTransactionStatus status
    );

    Optional<PendingTransactionJpaEntity> findByIdAndUserId(String id, String userId);

    boolean existsByUserIdAndExternalHash(String userId, String externalHash);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM PendingTransactionJpaEntity p WHERE p.userId = :userId")
    int deleteAllByUserId(@Param("userId") String userId);
}
