package br.com.aprovatrack.library.application;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import jakarta.persistence.EntityNotFoundException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.*;

@Service
public class LearningContentService {
    public record Content(UUID id, String name, String description, Instant createdAt, Instant updatedAt) {}
    private final JdbcTemplate jdbc;

    public LearningContentService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional(readOnly = true)
    public List<Content> list(UUID owner, int page, int size, String query) {
        int safePage=Math.max(0,page), safeSize=Math.min(100,Math.max(1,size));
        String term=query==null?null:query.trim();
        return jdbc.query("""
            SELECT id,name,description,created_at,updated_at FROM app.learning_content
            WHERE owner_id=? AND archived_at IS NULL AND (? IS NULL OR name ILIKE '%' || ? || '%')
            ORDER BY name,id LIMIT ? OFFSET ?
            """, this::map, owner, term, term, safeSize, safePage*safeSize);
    }

    @Transactional(readOnly = true)
    public Content get(UUID owner, UUID id) {
        return jdbc.query("""
            SELECT id,name,description,created_at,updated_at FROM app.learning_content
            WHERE owner_id=? AND id=? AND archived_at IS NULL
            """, this::map, owner, id).stream().findFirst()
                .orElseThrow(() -> new EntityNotFoundException("Learning content not found"));
    }

    @Transactional
    public Content create(UUID owner, String name, String description) {
        String normalized=requiredName(name);
        UUID id=UUID.randomUUID();
        Instant now=Instant.now();
        jdbc.update("""
            INSERT INTO app.learning_content(id,owner_id,name,description,created_at,updated_at)
            VALUES (?,?,?,?,?,?)
            """,id,owner,normalized,clean(description),now,now);
        return get(owner,id);
    }

    @Transactional
    public Content update(UUID owner, UUID id, String name, String description) {
        get(owner,id);
        jdbc.update("""
            UPDATE app.learning_content SET name=?,description=?,updated_at=now()
            WHERE owner_id=? AND id=? AND archived_at IS NULL
            """,requiredName(name),clean(description),owner,id);
        return get(owner,id);
    }

    @Transactional
    public void archive(UUID owner, UUID id) {
        get(owner,id);
        jdbc.update("UPDATE app.learning_content SET archived_at=now(),updated_at=now() WHERE owner_id=? AND id=?",owner,id);
    }

    @Transactional
    public void reactivate(UUID owner, UUID id) {
        int changed=jdbc.update("UPDATE app.learning_content SET archived_at=NULL,updated_at=now() WHERE owner_id=? AND id=? AND archived_at IS NOT NULL",owner,id);
        if(changed==0) {
            Integer exists=jdbc.queryForObject("SELECT COUNT(*) FROM app.learning_content WHERE owner_id=? AND id=?",Integer.class,owner,id);
            if(exists==null||exists==0) throw new EntityNotFoundException("Learning content not found");
        }
    }

    @Transactional
    public void associateDiscipline(UUID owner, UUID disciplineId, UUID contentId) {
        requireDiscipline(owner,disciplineId); get(owner,contentId);
        jdbc.update("""
            INSERT INTO app.discipline_content(user_id,discipline_id,content_id) VALUES (?,?,?)
            ON CONFLICT DO NOTHING
            """,owner,disciplineId,contentId);
    }

    @Transactional
    public void disassociateDiscipline(UUID owner, UUID disciplineId, UUID contentId) {
        requireDiscipline(owner,disciplineId);
        jdbc.update("DELETE FROM app.discipline_content WHERE user_id=? AND discipline_id=? AND content_id=?",owner,disciplineId,contentId);
    }

    @Transactional(readOnly = true)
    public List<Content> byDiscipline(UUID owner, UUID disciplineId) {
        requireDiscipline(owner,disciplineId);
        return jdbc.query("""
            SELECT c.id,c.name,c.description,c.created_at,c.updated_at
            FROM app.learning_content c JOIN app.discipline_content dc
              ON dc.content_id=c.id AND dc.user_id=c.owner_id
            WHERE dc.user_id=? AND dc.discipline_id=? AND c.archived_at IS NULL
            ORDER BY c.name,c.id
            """,this::map,owner,disciplineId);
    }

    @Transactional
    public void addChild(UUID owner, UUID parentId, UUID childId) {
        if(parentId.equals(childId)) throw cycleConflict();
        get(owner,parentId); get(owner,childId);
        // Serialize graph changes for this owner so concurrent opposite edges cannot create a cycle.
        jdbc.queryForObject("SELECT id FROM app.user_account WHERE id=? FOR UPDATE",UUID.class,owner);
        Boolean cycle=jdbc.queryForObject("""
            WITH RECURSIVE descendants(id) AS (
                SELECT child_content_id FROM app.content_hierarchy
                WHERE user_id=? AND parent_content_id=?
                UNION
                SELECT h.child_content_id FROM app.content_hierarchy h
                JOIN descendants d ON h.parent_content_id=d.id
                WHERE h.user_id=?
            )
            SELECT EXISTS(SELECT 1 FROM descendants WHERE id=?)
            """,Boolean.class,owner,childId,owner,parentId);
        if(Boolean.TRUE.equals(cycle)) throw cycleConflict();
        jdbc.update("""
            INSERT INTO app.content_hierarchy(user_id,parent_content_id,child_content_id)
            VALUES (?,?,?) ON CONFLICT DO NOTHING
            """,owner,parentId,childId);
    }

    @Transactional
    public void removeChild(UUID owner, UUID parentId, UUID childId) {
        get(owner,parentId); get(owner,childId);
        jdbc.update("DELETE FROM app.content_hierarchy WHERE user_id=? AND parent_content_id=? AND child_content_id=?",
                owner,parentId,childId);
    }

    @Transactional(readOnly = true)
    public List<Content> parents(UUID owner, UUID id) { return related(owner,id,true); }
    @Transactional(readOnly = true)
    public List<Content> children(UUID owner, UUID id) { return related(owner,id,false); }

    private List<Content> related(UUID owner, UUID id, boolean parents) {
        get(owner,id);
        String sql=parents?"""
            SELECT c.id,c.name,c.description,c.created_at,c.updated_at
            FROM app.content_hierarchy h JOIN app.learning_content c
              ON c.id=h.parent_content_id AND c.owner_id=h.user_id
            WHERE h.user_id=? AND h.child_content_id=? AND c.archived_at IS NULL ORDER BY c.name,c.id
            """:"""
            SELECT c.id,c.name,c.description,c.created_at,c.updated_at
            FROM app.content_hierarchy h JOIN app.learning_content c
              ON c.id=h.child_content_id AND c.owner_id=h.user_id
            WHERE h.user_id=? AND h.parent_content_id=? AND c.archived_at IS NULL ORDER BY c.name,c.id
            """;
        return jdbc.query(sql,this::map,owner,id);
    }

    private void requireDiscipline(UUID owner, UUID id) {
        Integer count=jdbc.queryForObject("SELECT COUNT(*) FROM app.discipline WHERE owner_id=? AND id=? AND archived_at IS NULL",Integer.class,owner,id);
        if(count==null||count==0) throw new EntityNotFoundException("Discipline not found");
    }
    private Content map(ResultSet rs,int row) throws SQLException {
        return new Content(rs.getObject("id",UUID.class),rs.getString("name"),rs.getString("description"),
                rs.getTimestamp("created_at").toInstant(),rs.getTimestamp("updated_at").toInstant());
    }
    private String requiredName(String name) {
        if(name==null||name.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Content name is required");
        String value=name.trim();
        if(value.length()>180) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Content name must have at most 180 characters");
        return value;
    }
    private String clean(String value) { return value==null||value.isBlank()?null:value.trim(); }
    private ResponseStatusException cycleConflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT,"This relationship would create a content hierarchy cycle");
    }
}
