package com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity;

import com.microexpense.tracker.domain.model.UserAccount;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "users")
public class UserAccountJpaEntity {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Column(name = "email", length = 120, nullable = false, unique = true)
    private String email;

    @Column(name = "password_hash", length = 100, nullable = false)
    private String passwordHash;

    @Column(name = "full_name", length = 80, nullable = false)
    private String fullName;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected UserAccountJpaEntity() {
    }

    public static UserAccountJpaEntity fromDomain(UserAccount user) {
        UserAccountJpaEntity entity = new UserAccountJpaEntity();
        entity.id = user.id();
        entity.email = user.email();
        entity.passwordHash = user.passwordHash();
        entity.fullName = user.fullName();
        entity.createdAt = user.createdAt();
        return entity;
    }

    public UserAccount toDomain() {
        return UserAccount.reconstitute(id, email, passwordHash, fullName, createdAt);
    }

    public String getId() {
        return id;
    }
}
