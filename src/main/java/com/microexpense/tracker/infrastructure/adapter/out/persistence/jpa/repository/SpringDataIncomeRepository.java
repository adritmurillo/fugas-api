package com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.repository;

import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity.IncomeJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Set;

public interface SpringDataIncomeRepository extends JpaRepository<IncomeJpaEntity, String> {

    List<IncomeJpaEntity> findAllByUserIdAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(String userId);

    List<IncomeJpaEntity> findAllByUserIdAndUpdatedAtGreaterThanEqualOrderByUpdatedAtAscIdAsc(
            String userId, Instant since
    );

    @Query("SELECT i.externalHash FROM IncomeJpaEntity i WHERE i.userId = :userId AND i.externalHash IN :hashes")
    Set<String> findExistingExternalHashes(@Param("userId") String userId, @Param("hashes") Set<String> hashes);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE IncomeJpaEntity i SET i.deletedAt = :now, i.updatedAt = :now "
            + "WHERE i.id = :id AND i.userId = :userId AND i.deletedAt IS NULL")
    int softDeleteByIdAndUserId(@Param("id") String id, @Param("userId") String userId, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM IncomeJpaEntity i WHERE i.userId = :userId")
    void deleteAllByUserId(@Param("userId") String userId);
}
