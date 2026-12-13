package br.com.aprovatrack.library.infrastructure.persistence;

import jakarta.persistence.*;
import org.hibernate.annotations.UuidGenerator;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name="discipline", schema="app")
public class DisciplineEntity {
    @Id @UuidGenerator private UUID id;
    @Column(name="owner_id", nullable=false) private UUID ownerId;
    @Column(nullable=false, length=120) private String name;
    @Column(length=1000) private String description;
    @Column(name="archived_at") private Instant archivedAt;
    @Column(name="created_at", nullable=false, updatable=false) private Instant createdAt;
    @Column(name="updated_at", nullable=false) private Instant updatedAt;
    protected DisciplineEntity() {}
    private DisciplineEntity(UUID ownerId,String name,String description){
        this.ownerId=ownerId;this.name=name;this.description=description;
    }
    public static DisciplineEntity create(UUID ownerId,String name,String description){
        return new DisciplineEntity(ownerId,name,description);
    }
    @PrePersist void onCreate(){Instant now=Instant.now();createdAt=now;updatedAt=now;}
    @PreUpdate void onUpdate(){updatedAt=Instant.now();}
    public void update(String name,String description){this.name=name;this.description=description;}
    public void archive(){if(archivedAt==null)archivedAt=Instant.now();}
    public UUID getId(){return id;}
    public UUID getOwnerId(){return ownerId;}
    public String getName(){return name;}
    public String getDescription(){return description;}
    public Instant getArchivedAt(){return archivedAt;}
}