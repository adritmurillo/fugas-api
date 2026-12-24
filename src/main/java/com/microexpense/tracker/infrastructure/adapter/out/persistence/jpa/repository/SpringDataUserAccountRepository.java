package com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.repository;

import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity.UserAccountJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SpringDataUserAccountRepository extends JpaRepository<UserAccountJpaEntity, String> {

    Optional<UserAccountJpaEntity> findByEmail(String email);

    boolean existsByEmail(String email);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM UserAccountJpaEntity u WHERE u.id = :id")
    int deleteByIdReturningCount(@Param("id") String id);
}
