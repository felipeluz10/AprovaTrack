package br.com.aprovatrack.library.application;

import br.com.aprovatrack.library.infrastructure.persistence.*;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.util.*;

@Service
public class LibraryService {
    private final CategoryRepository categories;
    private final DisciplineRepository disciplines;
    private final JdbcTemplate jdbc;

    public LibraryService(CategoryRepository categories,DisciplineRepository disciplines,JdbcTemplate jdbc){
        this.categories=categories;this.disciplines=disciplines;this.jdbc=jdbc;
    }

    @Transactional(readOnly=true)
    public List<CategoryEntity> categories(UUID owner){return categories.findAllByOwnerIdAndArchivedAtIsNullOrderByNameAsc(owner);}
    @Transactional
    public CategoryEntity createCategory(UUID owner,String name,String description){
        String normalized=name.trim();
        if(categories.existsByOwnerIdAndNameIgnoreCaseAndArchivedAtIsNull(owner,normalized))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Category name already exists");
        return categories.save(CategoryEntity.create(owner,normalized,clean(description)));
    }
    @Transactional
    public CategoryEntity updateCategory(UUID owner,UUID id,String name,String description){
        CategoryEntity entity=category(owner,id);String normalized=name.trim();
        if(categories.existsByOwnerIdAndNameIgnoreCaseAndArchivedAtIsNullAndIdNot(owner,normalized,id))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Category name already exists");
        entity.update(normalized,clean(description));return entity;
    }
    @Transactional
    public void archiveCategory(UUID owner,UUID id){category(owner,id).archive();}

    @Transactional(readOnly=true)
    public List<DisciplineEntity> disciplines(UUID owner){return disciplines.findAllByOwnerIdAndArchivedAtIsNullOrderByNameAsc(owner);}
    @Transactional
    public DisciplineEntity createDiscipline(UUID owner,String name,String description){
        String normalized=name.trim();
        if(disciplines.existsByOwnerIdAndNameIgnoreCaseAndArchivedAtIsNull(owner,normalized))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Discipline name already exists");
        return disciplines.save(DisciplineEntity.create(owner,normalized,clean(description)));
    }
    @Transactional
    public DisciplineEntity updateDiscipline(UUID owner,UUID id,String name,String description){
        DisciplineEntity entity=discipline(owner,id);String normalized=name.trim();
        if(disciplines.existsByOwnerIdAndNameIgnoreCaseAndArchivedAtIsNullAndIdNot(owner,normalized,id))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Discipline name already exists");
        entity.update(normalized,clean(description));return entity;
    }
    @Transactional
    public void archiveDiscipline(UUID owner,UUID id){discipline(owner,id).archive();}

    @Transactional
    public void associate(UUID owner,UUID categoryId,UUID disciplineId){
        category(owner,categoryId);discipline(owner,disciplineId);
        jdbc.update("""
            INSERT INTO app.category_discipline(user_id,category_id,discipline_id)
            VALUES (?,?,?) ON CONFLICT DO NOTHING
            """,owner,categoryId,disciplineId);
    }
    @Transactional
    public void disassociate(UUID owner,UUID categoryId,UUID disciplineId){
        category(owner,categoryId);
        jdbc.update("DELETE FROM app.category_discipline WHERE user_id=? AND category_id=? AND discipline_id=?",
                owner,categoryId,disciplineId);
    }
    @Transactional(readOnly=true)
    public List<DisciplineEntity> disciplinesForCategory(UUID owner,UUID categoryId){
        category(owner,categoryId);
        List<UUID> ids=jdbc.query("SELECT discipline_id FROM app.category_discipline WHERE user_id=? AND category_id=?",
                (rs,row)->rs.getObject(1,UUID.class),owner,categoryId);
        if(ids.isEmpty())return List.of();
        return disciplines.findAllByIdInAndOwnerIdAndArchivedAtIsNullOrderByNameAsc(ids,owner);
    }
    private CategoryEntity category(UUID owner,UUID id){
        return categories.findByIdAndOwnerIdAndArchivedAtIsNull(id,owner)
                .orElseThrow(()->new EntityNotFoundException("Category not found"));
    }
    private DisciplineEntity discipline(UUID owner,UUID id){
        return disciplines.findByIdAndOwnerIdAndArchivedAtIsNull(id,owner)
                .orElseThrow(()->new EntityNotFoundException("Discipline not found"));
    }
    private String clean(String value){return value==null||value.isBlank()?null:value.trim();}
}