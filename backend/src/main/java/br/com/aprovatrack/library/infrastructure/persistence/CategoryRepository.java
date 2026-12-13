package br.com.aprovatrack.library.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface CategoryRepository extends JpaRepository<CategoryEntity,UUID> {
    List<CategoryEntity> findAllByOwnerIdAndArchivedAtIsNullOrderByNameAsc(UUID ownerId);
    Optional<CategoryEntity> findByIdAndOwnerIdAndArchivedAtIsNull(UUID id,UUID ownerId);
    boolean existsByOwnerIdAndNameIgnoreCaseAndArchivedAtIsNull(UUID ownerId,String name);
    boolean existsByOwnerIdAndNameIgnoreCaseAndArchivedAtIsNullAndIdNot(UUID ownerId,String name,UUID id);
}