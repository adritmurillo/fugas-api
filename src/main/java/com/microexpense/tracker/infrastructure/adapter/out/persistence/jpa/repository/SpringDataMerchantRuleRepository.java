package com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.repository;

import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity.MerchantRuleId;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity.MerchantRuleJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SpringDataMerchantRuleRepository extends JpaRepository<MerchantRuleJpaEntity, MerchantRuleId> {

    List<MerchantRuleJpaEntity> findAllByIdUserIdOrderByUpdatedAtDesc(String userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM MerchantRuleJpaEntity r WHERE r.id.userId = :userId AND r.id.entryKind = :entryKind AND r.id.merchantKey = :merchantKey")
    int deleteByUserAndKindAndKey(
            @Param("userId") String userId,
            @Param("entryKind") String entryKind,
            @Param("merchantKey") String merchantKey
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM MerchantRuleJpaEntity r WHERE r.id.userId = :userId")
    int deleteAllByUserId(@Param("userId") String userId);
}
