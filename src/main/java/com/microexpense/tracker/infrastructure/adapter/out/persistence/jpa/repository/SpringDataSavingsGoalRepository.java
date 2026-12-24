package com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.repository;

import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity.SavingsGoalJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SpringDataSavingsGoalRepository extends JpaRepository<SavingsGoalJpaEntity, String> {

    List<SavingsGoalJpaEntity> findAllByUserIdAndDeletedAtIsNull(String userId);

    Optional<SavingsGoalJpaEntity> findByIdAndUserIdAndDeletedAtIsNull(String id, String userId);

    List<SavingsGoalJpaEntity> findAllByUserIdAndUpdatedAtGreaterThanEqualOrderByUpdatedAtAscIdAsc(
            String userId, Instant since
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE SavingsGoalJpaEntity g SET g.deletedAt = :now, g.updatedAt = :now "
            + "WHERE g.id = :id AND g.userId = :userId AND g.deletedAt IS NULL")
    int softDeleteByIdAndUserId(@Param("id") String id, @Param("userId") String userId, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM SavingsGoalJpaEntity g WHERE g.userId = :userId")
    void deleteAllByUserId(@Param("userId") String userId);
}
