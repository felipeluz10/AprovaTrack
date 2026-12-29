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
import java.util.Set;
import java.util.UUID;

@Service
public class MaterialReadingService {
    private final JdbcTemplate jdbc;
    public MaterialReadingService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public record Position(UUID id, UUID materialId, UUID contentId, Integer pageNumber,
                           String locator, int progressPercent, Instant updatedAt) {}
    public record Session(UUID id, UUID materialId, UUID contentId, String status, Instant startedAt,
                          Instant pausedAt, Instant endedAt, long activeSeconds) {}
    public record Annotation(UUID id, UUID materialId, UUID contentId, Integer pageNumber, String locator,
                             String body, Instant createdAt, Instant updatedAt) {}

    @Transactional(readOnly=true)
    public Position position(UUID owner, UUID material, UUID content) {
        requireMaterial(owner, material); if (content != null) requireContent(owner, content);
        return jdbc.query("""
            SELECT id,material_id,content_id,page_number,locator,progress_percent,updated_at
            FROM app.material_reading_position
            WHERE owner_id=? AND material_id=? AND content_id IS NOT DISTINCT FROM ?
            """, (rs,n)->mapPosition(rs), owner, material, content).stream().findFirst()
            .orElse(new Position(null, material, content, null, null, 0, null));
    }

    @Transactional
    public Position savePosition(UUID owner, UUID material, UUID content, Integer page, String locator, Integer percent) {
        requireMaterial(owner, material); if (content != null) requireContent(owner, content);
        if (page != null && page < 1) throw bad("Page number must be positive");
        if (percent == null || percent < 0 || percent > 100) throw bad("Progress must be between 0 and 100");
        if (content == null) {
            jdbc.update("""
                INSERT INTO app.material_reading_position(id,owner_id,material_id,content_id,page_number,locator,progress_percent,updated_at)
                VALUES (?,?,?,?,?,?,?,now())
                ON CONFLICT (owner_id,material_id) WHERE content_id IS NULL
                DO UPDATE SET page_number=EXCLUDED.page_number,locator=EXCLUDED.locator,
                  progress_percent=EXCLUDED.progress_percent,updated_at=now()
                """, UUID.randomUUID(), owner, material, null, page, clean(locator), percent);
        } else {
            jdbc.update("""
                INSERT INTO app.material_reading_position(id,owner_id,material_id,content_id,page_number,locator,progress_percent,updated_at)
                VALUES (?,?,?,?,?,?,?,now())
                ON CONFLICT (owner_id,material_id,content_id) WHERE content_id IS NOT NULL
                DO UPDATE SET page_number=EXCLUDED.page_number,locator=EXCLUDED.locator,
                  progress_percent=EXCLUDED.progress_percent,updated_at=now()
                """, UUID.randomUUID(), owner, material, content, page, clean(locator), percent);
        }
        return position(owner, material, content);
    }

    @Transactional
    public Session start(UUID owner, UUID material, UUID content) {
        requireMaterial(owner, material); if (content != null) requireContent(owner, content);
        if (jdbc.queryForObject("SELECT COUNT(*) FROM app.material_reading_session WHERE owner_id=? AND status='RUNNING'",
                Integer.class, owner) > 0) throw conflict("Another reading session is already running");
        UUID id=UUID.randomUUID(); Timestamp now=Timestamp.from(Instant.now());
        jdbc.update("INSERT INTO app.material_reading_session(id,owner_id,material_id,content_id,status,started_at) VALUES(?,?,?,?, 'RUNNING',?)",
                id,owner,material,content,now);
        jdbc.update("INSERT INTO app.material_reading_segment(id,owner_id,session_id,started_at) VALUES(?,?,?,?)",
                UUID.randomUUID(),owner,id,now);
        return session(owner,id);
    }

    @Transactional
    public Session pause(UUID owner, UUID material, UUID id) {
        Session s=requireSessionForMaterial(owner,material,id); if (!s.status().equals("RUNNING")) throw conflict("Only running sessions can be paused");
        Timestamp now=Timestamp.from(Instant.now());
        jdbc.update("UPDATE app.material_reading_segment SET ended_at=? WHERE owner_id=? AND session_id=? AND ended_at IS NULL",now,owner,id);
        jdbc.update("UPDATE app.material_reading_session SET status='PAUSED',paused_at=? WHERE owner_id=? AND id=?",now,owner,id);
        return session(owner,id);
    }

    @Transactional
    public Session resume(UUID owner, UUID material, UUID id) {
        Session s=requireSessionForMaterial(owner,material,id); if (!s.status().equals("PAUSED")) throw conflict("Only paused sessions can be resumed");
        if (jdbc.queryForObject("SELECT COUNT(*) FROM app.material_reading_session WHERE owner_id=? AND status='RUNNING'",
                Integer.class, owner) > 0) throw conflict("Another reading session is already running");
        Timestamp now=Timestamp.from(Instant.now());
        jdbc.update("UPDATE app.material_reading_session SET status='RUNNING',paused_at=NULL WHERE owner_id=? AND id=?",owner,id);
        jdbc.update("INSERT INTO app.material_reading_segment(id,owner_id,session_id,started_at) VALUES(?,?,?,?)",UUID.randomUUID(),owner,id,now);
        return session(owner,id);
    }

    @Transactional
    public Session finish(UUID owner, UUID material, UUID id) {
        Session s=requireSessionForMaterial(owner,material,id); if (s.status().equals("COMPLETED")) throw conflict("Reading session is already completed");
        Timestamp now=Timestamp.from(Instant.now());
        if (s.status().equals("RUNNING"))
            jdbc.update("UPDATE app.material_reading_segment SET ended_at=? WHERE owner_id=? AND session_id=? AND ended_at IS NULL",now,owner,id);
        jdbc.update("UPDATE app.material_reading_session SET status='COMPLETED',ended_at=?,paused_at=NULL WHERE owner_id=? AND id=?",now,owner,id);
        return session(owner,id);
    }

    @Transactional(readOnly=true)
    public Session current(UUID owner, UUID material) {
        requireMaterial(owner,material);
        UUID id=jdbc.query("SELECT id FROM app.material_reading_session WHERE owner_id=? AND material_id=? AND status IN ('RUNNING','PAUSED') ORDER BY started_at DESC LIMIT 1",
                rs->rs.next()?rs.getObject(1,UUID.class):null,owner,material);
        return id==null?null:session(owner,id);
    }

    @Transactional(readOnly=true)
    public List<Session> history(UUID owner, UUID material) {
        requireMaterial(owner,material);
        return jdbc.query("SELECT id FROM app.material_reading_session WHERE owner_id=? AND material_id=? ORDER BY started_at DESC LIMIT 100",
                (rs,n)->session(owner,rs.getObject(1,UUID.class)),owner,material);
    }

    @Transactional(readOnly=true)
    public List<Annotation> annotations(UUID owner, UUID material, UUID content) {
        requireMaterial(owner,material); if(content!=null) requireContent(owner,content);
        return jdbc.query("""
            SELECT id,material_id,content_id,page_number,locator,body,created_at,updated_at
            FROM app.material_annotation WHERE owner_id=? AND material_id=? AND content_id IS NOT DISTINCT FROM ?
              AND archived_at IS NULL ORDER BY page_number NULLS LAST,created_at DESC
            """,this::mapAnnotation,owner,material,content);
    }

    @Transactional
    public Annotation createAnnotation(UUID owner, UUID material, UUID content, Integer page, String locator, String body) {
        requireMaterial(owner,material); if(content!=null) requireContent(owner,content);
        if(page!=null&&page<1) throw bad("Page number must be positive");
        if(body==null||body.isBlank()) throw bad("Annotation body is required");
        UUID id=UUID.randomUUID(); Timestamp now=Timestamp.from(Instant.now());
        jdbc.update("INSERT INTO app.material_annotation(id,owner_id,material_id,content_id,page_number,locator,body,created_at,updated_at) VALUES(?,?,?,?,?,?,?,?,?)",
                id,owner,material,content,page,clean(locator),body.trim(),now,now);
        return annotation(owner,id);
    }

    @Transactional
    public Annotation updateAnnotation(UUID owner, UUID material, UUID id, Integer page, String locator, String body) {
        requireMaterial(owner, material); Annotation existing=annotation(owner,id);
        if (!existing.materialId().equals(material)) throw new EntityNotFoundException("Annotation not found");
        if(page!=null&&page<1) throw bad("Page number must be positive");
        if(body==null||body.isBlank()) throw bad("Annotation body is required");
        jdbc.update("UPDATE app.material_annotation SET page_number=?,locator=?,body=?,updated_at=now() WHERE owner_id=? AND id=? AND archived_at IS NULL",
                page,clean(locator),body.trim(),owner,id);
        return annotation(owner,id);
    }

    @Transactional
    public void archiveAnnotation(UUID owner, UUID material, UUID id) {
        requireMaterial(owner, material); Annotation existing=annotation(owner,id);
        if (!existing.materialId().equals(material)) throw new EntityNotFoundException("Annotation not found");
        jdbc.update("UPDATE app.material_annotation SET archived_at=now(),updated_at=now() WHERE owner_id=? AND id=?",owner,id);
    }

    @Transactional(readOnly=true)
    public Annotation annotation(UUID owner, UUID id) {
        return jdbc.query("""
            SELECT id,material_id,content_id,page_number,locator,body,created_at,updated_at
            FROM app.material_annotation WHERE owner_id=? AND id=? AND archived_at IS NULL
            """,this::mapAnnotation,owner,id).stream().findFirst().orElseThrow(()->new EntityNotFoundException("Annotation not found"));
    }

    @Transactional(readOnly=true)
    public Session session(UUID owner, UUID id) {
        return jdbc.query("""
            SELECT s.id,s.material_id,s.content_id,s.status,s.started_at,s.paused_at,s.ended_at,
              COALESCE((SELECT SUM(EXTRACT(EPOCH FROM (COALESCE(g.ended_at,now())-g.started_at))::bigint)
                FROM app.material_reading_segment g WHERE g.owner_id=s.owner_id AND g.session_id=s.id),0) active_seconds
            FROM app.material_reading_session s WHERE s.owner_id=? AND s.id=?
            """,rs->{if(!rs.next())throw new EntityNotFoundException("Reading session not found");
                return new Session(rs.getObject(1,UUID.class),rs.getObject(2,UUID.class),rs.getObject(3,UUID.class),rs.getString(4),
                    rs.getTimestamp(5).toInstant(),rs.getTimestamp(6)==null?null:rs.getTimestamp(6).toInstant(),
                    rs.getTimestamp(7)==null?null:rs.getTimestamp(7).toInstant(),rs.getLong(8));},owner,id);
    }

    private Session requireSessionForMaterial(UUID owner, UUID material, UUID id) {
        Session existing=session(owner,id);
        if (!existing.materialId().equals(material)) throw new EntityNotFoundException("Reading session not found");
        return existing;
    }

    private Position mapPosition(ResultSet r)throws SQLException {
        return new Position(r.getObject("id",UUID.class),r.getObject("material_id",UUID.class),r.getObject("content_id",UUID.class),
                (Integer)r.getObject("page_number"),r.getString("locator"),r.getInt("progress_percent"),r.getTimestamp("updated_at").toInstant());
    }
    private Annotation mapAnnotation(ResultSet r,int n)throws SQLException {
        return new Annotation(r.getObject("id",UUID.class),r.getObject("material_id",UUID.class),r.getObject("content_id",UUID.class),
                (Integer)r.getObject("page_number"),r.getString("locator"),r.getString("body"),r.getTimestamp("created_at").toInstant(),r.getTimestamp("updated_at").toInstant());
    }
    private void requireMaterial(UUID owner,UUID id) {
        Integer n=jdbc.queryForObject("SELECT COUNT(*) FROM app.study_material WHERE owner_id=? AND id=?",Integer.class,owner,id);
        if(n==null||n==0) throw new EntityNotFoundException("Study material not found");
    }
    private void requireContent(UUID owner,UUID id) {
        Integer n=jdbc.queryForObject("SELECT COUNT(*) FROM app.learning_content WHERE owner_id=? AND id=? AND archived_at IS NULL",Integer.class,owner,id);
        if(n==null||n==0) throw new EntityNotFoundException("Learning content not found");
    }
    private String clean(String s){return s==null||s.isBlank()?null:s.trim();}
    private ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
    private ResponseStatusException conflict(String m){return new ResponseStatusException(HttpStatus.CONFLICT,m);}
}
