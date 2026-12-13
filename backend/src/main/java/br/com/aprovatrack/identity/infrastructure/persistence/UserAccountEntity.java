package br.com.aprovatrack.identity.infrastructure.persistence;

import jakarta.persistence.*;
import org.hibernate.annotations.UuidGenerator;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_account", schema = "app")
public class UserAccountEntity {
    @Id @UuidGenerator private UUID id;
    @Column(nullable = false, length = 320) private String email;
    @Column(name = "display_name", nullable = false, length = 120) private String displayName;
    @Column(name = "password_hash", nullable = false, length = 255) private String passwordHash;
    @Column(nullable = false) private boolean enabled = true;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    protected UserAccountEntity() {}
    private UserAccountEntity(String email, String displayName, String passwordHash) {
        this.email=email; this.displayName=displayName; this.passwordHash=passwordHash;
    }
    public static UserAccountEntity create(String email, String displayName, String passwordHash) {
        return new UserAccountEntity(email, displayName, passwordHash);
    }
    @PrePersist void onCreate() { Instant now=Instant.now(); createdAt=now; updatedAt=now; }
    @PreUpdate void onUpdate() { updatedAt=Instant.now(); }
    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public String getDisplayName() { return displayName; }
    public String getPasswordHash() { return passwordHash; }
    public boolean isEnabled() { return enabled; }
}