package com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.repository;

import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity.ExpenseJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Set;

public interface SpringDataExpenseRepository extends JpaRepository<ExpenseJpaEntity, String> {

    List<ExpenseJpaEntity> findAllByUserIdAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(String userId);

    List<ExpenseJpaEntity> findAllByUserIdAndUpdatedAtGreaterThanEqualOrderByUpdatedAtAscIdAsc(
            String userId, Instant since
    );

    @Query("SELECT e.externalHash FROM ExpenseJpaEntity e WHERE e.userId = :userId AND e.externalHash IN :hashes")
    Set<String> findExistingExternalHashes(@Param("userId") String userId, @Param("hashes") Set<String> hashes);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE ExpenseJpaEntity e SET e.deletedAt = :now, e.updatedAt = :now "
            + "WHERE e.id = :id AND e.userId = :userId AND e.deletedAt IS NULL")
    int softDeleteByIdAndUserId(@Param("id") String id, @Param("userId") String userId, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM ExpenseJpaEntity e WHERE e.userId = :userId")
    void deleteAllByUserId(@Param("userId") String userId);
}
