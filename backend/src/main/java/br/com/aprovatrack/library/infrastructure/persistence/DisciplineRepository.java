package br.com.aprovatrack.library.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface DisciplineRepository extends JpaRepository<DisciplineEntity,UUID> {
    List<DisciplineEntity> findAllByOwnerIdAndArchivedAtIsNullOrderByNameAsc(UUID ownerId);
    List<DisciplineEntity> findAllByIdInAndOwnerIdAndArchivedAtIsNullOrderByNameAsc(Collection<UUID> ids,UUID ownerId);
    Optional<DisciplineEntity> findByIdAndOwnerIdAndArchivedAtIsNull(UUID id,UUID ownerId);
    boolean existsByOwnerIdAndNameIgnoreCaseAndArchivedAtIsNull(UUID ownerId,String name);
    boolean existsByOwnerIdAndNameIgnoreCaseAndArchivedAtIsNullAndIdNot(UUID ownerId,String name,UUID id);
}