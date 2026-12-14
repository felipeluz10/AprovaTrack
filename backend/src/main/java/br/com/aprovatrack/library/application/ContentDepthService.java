package br.com.aprovatrack.library.application;

import jakarta.persistence.EntityNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class ContentDepthService {
    public record Depth(UUID id, UUID contentId, String code, String name, int sequenceOrder,
                        String description, String masteryCriteria) {}
    public record Objective(UUID id, UUID depthId, String description, int sequenceOrder) {}
    private final JdbcTemplate jdbc;
    public ContentDepthService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional
    public void createDefaults(UUID owner, UUID contentId) {
        requireContent(owner, contentId);
        String[][] defaults = {
            {"BASIC","Básico","1"},
            {"INTERMEDIATE","Intermediário","2"},
            {"ADVANCED","Avançado","3"},
            {"SPECIALIZED","Especializado","4"}
        };
        for (String[] level : defaults) {
            jdbc.update("""
                INSERT INTO app.content_depth(id,owner_id,content_id,code,name,sequence_order,created_at,updated_at)
                VALUES (?,?,?,?,?,?,now(),now()) ON CONFLICT (content_id,code) DO NOTHING
                """, UUID.randomUUID(), owner, contentId, level[0], level[1], Integer.parseInt(level[2]));
        }
    }

    @Transactional(readOnly = true)
    public List<Depth> list(UUID owner, UUID contentId) {
        requireContent(owner, contentId);
        return jdbc.query("""
            SELECT id,content_id,code,name,sequence_order,description,mastery_criteria
            FROM app.content_depth WHERE owner_id=? AND content_id=? ORDER BY sequence_order,id
            """, this::mapDepth, owner, contentId);
    }

    @Transactional
    public Depth create(UUID owner, UUID contentId, String code, String name, Integer order,
                        String description, String criteria) {
        requireContent(owner, contentId);
        if (code == null || !code.matches("[A-Z][A-Z0-9_]{1,39}"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Code must use uppercase letters, digits and underscores");
        if (name == null || name.isBlank() || name.trim().length() > 100)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Depth name is required (max 100 characters)");
        int sequence = order == null ? jdbc.queryForObject(
                "SELECT COALESCE(MAX(sequence_order),0)+1 FROM app.content_depth WHERE owner_id=? AND content_id=?",
                Integer.class, owner, contentId) : order;
        UUID id = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO app.content_depth(id,owner_id,content_id,code,name,sequence_order,description,mastery_criteria,created_at,updated_at)
            VALUES (?,?,?,?,?,?,?,?,now(),now())
            """, id, owner, contentId, code, name.trim(), sequence, clean(description), clean(criteria));
        return jdbc.queryForObject("""
            SELECT id,content_id,code,name,sequence_order,description,mastery_criteria
            FROM app.content_depth WHERE owner_id=? AND id=?
            """, this::mapDepth, owner, id);
    }

    @Transactional
    public Objective addObjective(UUID owner, UUID depthId, String description, Integer order) {
        requireDepth(owner, depthId);
        if (description == null || description.isBlank() || description.trim().length() > 1000)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Objective is required (max 1000 characters)");
        int sequence = order == null ? jdbc.queryForObject(
                "SELECT COALESCE(MAX(sequence_order),0)+1 FROM app.content_depth_objective WHERE owner_id=? AND depth_id=?",
                Integer.class, owner, depthId) : order;
        UUID id = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO app.content_depth_objective(id,owner_id,depth_id,description,sequence_order,created_at)
            VALUES (?,?,?,?,?,now())
            """, id, owner, depthId, description.trim(), sequence);
        return jdbc.queryForObject("""
            SELECT id,depth_id,description,sequence_order FROM app.content_depth_objective WHERE owner_id=? AND id=?
            """, this::mapObjective, owner, id);
    }

    @Transactional(readOnly = true)
    public List<Objective> objectives(UUID owner, UUID depthId) {
        requireDepth(owner, depthId);
        return jdbc.query("""
            SELECT id,depth_id,description,sequence_order FROM app.content_depth_objective
            WHERE owner_id=? AND depth_id=? ORDER BY sequence_order,id
            """, this::mapObjective, owner, depthId);
    }

    @Transactional
    public void addPrerequisite(UUID owner, UUID prerequisiteId, UUID depthId) {
        if (prerequisiteId.equals(depthId)) throw cycle();
        requireDepth(owner, prerequisiteId);
        requireDepth(owner, depthId);
        jdbc.queryForObject("SELECT id FROM app.user_account WHERE id=? FOR UPDATE", UUID.class, owner);
        Boolean createsCycle = jdbc.queryForObject("""
            WITH RECURSIVE successors(id) AS (
                SELECT depth_id FROM app.content_depth_prerequisite
                WHERE owner_id=? AND prerequisite_depth_id=?
                UNION
                SELECT p.depth_id FROM app.content_depth_prerequisite p
                JOIN successors s ON p.prerequisite_depth_id=s.id WHERE p.owner_id=?
            )
            SELECT EXISTS(SELECT 1 FROM successors WHERE id=?)
            """, Boolean.class, owner, depthId, owner, prerequisiteId);
        if (Boolean.TRUE.equals(createsCycle)) throw cycle();
        jdbc.update("""
            INSERT INTO app.content_depth_prerequisite(owner_id,prerequisite_depth_id,depth_id,created_at)
            VALUES (?,?,?,now()) ON CONFLICT DO NOTHING
            """, owner, prerequisiteId, depthId);
    }

    @Transactional(readOnly = true)
    public List<Depth> prerequisites(UUID owner, UUID depthId) {
        requireDepth(owner, depthId);
        return jdbc.query("""
            SELECT d.id,d.content_id,d.code,d.name,d.sequence_order,d.description,d.mastery_criteria
            FROM app.content_depth_prerequisite p JOIN app.content_depth d
              ON d.id=p.prerequisite_depth_id AND d.owner_id=p.owner_id
            WHERE p.owner_id=? AND p.depth_id=? ORDER BY d.sequence_order,d.name
            """, this::mapDepth, owner, depthId);
    }

    private void requireContent(UUID owner, UUID id) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM app.learning_content WHERE owner_id=? AND id=? AND archived_at IS NULL", Integer.class, owner, id);
        if (count == null || count == 0) throw new EntityNotFoundException("Learning content not found");
    }
    private void requireDepth(UUID owner, UUID id) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM app.content_depth WHERE owner_id=? AND id=?", Integer.class, owner, id);
        if (count == null || count == 0) throw new EntityNotFoundException("Content depth not found");
    }
    private Depth mapDepth(ResultSet rs, int row) throws SQLException {
        return new Depth(rs.getObject("id",UUID.class),rs.getObject("content_id",UUID.class),rs.getString("code"),
                rs.getString("name"),rs.getInt("sequence_order"),rs.getString("description"),rs.getString("mastery_criteria"));
    }
    private Objective mapObjective(ResultSet rs, int row) throws SQLException {
        return new Objective(rs.getObject("id",UUID.class),rs.getObject("depth_id",UUID.class),
                rs.getString("description"),rs.getInt("sequence_order"));
    }
    private String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private ResponseStatusException cycle() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "This prerequisite would create a cycle");
    }
}
