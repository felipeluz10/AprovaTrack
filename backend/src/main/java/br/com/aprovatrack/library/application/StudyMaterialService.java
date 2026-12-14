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
public class StudyMaterialService {
    private static final Set<String> TYPES = Set.of("BOOK","CHAPTER","HANDOUT","VIDEO","COURSE","ARTICLE","DOCUMENTATION","EXTERNAL_LINK");
    private static final Set<String> ROLES = Set.of("MAIN","COMPLEMENTARY");
    public record Material(UUID id, String title, String type, String authorOrganization, String description,
            String externalUrl, String editionVersion, String languageCode, String notes, Instant createdAt, Instant updatedAt) {}
    public record Association(UUID materialId, UUID contentId, UUID depthId, String role, int sequenceOrder,
            String recommendationNote, String title, String type) {}
    public record Progress(String status, int progressPercent, Instant updatedAt) {}
    private final JdbcTemplate jdbc;
    public StudyMaterialService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional(readOnly=true)
    public List<Material> list(UUID owner, int page, int size, String q, String type) {
        int safePage=Math.max(0,page), safeSize=Math.min(100,Math.max(1,size));
        String term=q==null||q.isBlank()?null:q.trim();
        String normalizedType=type==null||type.isBlank()?null:type.trim().toUpperCase();
        if(normalizedType!=null&&!TYPES.contains(normalizedType)) throw bad("Unsupported material type");
        return jdbc.query("""
            SELECT id,title,material_type,author_organization,description,external_url,edition_version,language_code,notes,created_at,updated_at
            FROM app.study_material WHERE owner_id=? AND archived_at IS NULL
              AND (? IS NULL OR title ILIKE '%' || ? || '%' OR author_organization ILIKE '%' || ? || '%')
              AND (? IS NULL OR material_type=?)
            ORDER BY title,id LIMIT ? OFFSET ?
            """,this::map,owner,term,term,term,normalizedType,normalizedType,safeSize,safePage*safeSize);
    }
    @Transactional(readOnly=true)
    public Material get(UUID owner, UUID id) {
        return jdbc.query("""
            SELECT id,title,material_type,author_organization,description,external_url,edition_version,language_code,notes,created_at,updated_at
            FROM app.study_material WHERE owner_id=? AND id=? AND archived_at IS NULL
            """,this::map,owner,id).stream().findFirst().orElseThrow(()->new EntityNotFoundException("Study material not found"));
    }
    @Transactional
    public Material create(UUID owner,String title,String type,String author,String description,String url,String edition,String language,String notes) {
        String cleanTitle=required(title,240,"Title");
        String cleanType=normalize(type,TYPES,"material type");
        UUID id=UUID.randomUUID(); Timestamp now=Timestamp.from(Instant.now());
        jdbc.update("""
            INSERT INTO app.study_material(id,owner_id,title,material_type,author_organization,description,external_url,edition_version,language_code,notes,created_at,updated_at)
            VALUES (?,?,?,?,?,?,?,?,?,?,?,?)
            """,id,owner,cleanTitle,cleanType,clean(author),clean(description),clean(url),clean(edition),clean(language),clean(notes),now,now);
        return get(owner,id);
    }
    @Transactional
    public Material update(UUID owner,UUID id,String title,String type,String author,String description,String url,String edition,String language,String notes) {
        get(owner,id);
        jdbc.update("""
            UPDATE app.study_material SET title=?,material_type=?,author_organization=?,description=?,external_url=?,edition_version=?,language_code=?,notes=?,updated_at=now()
            WHERE owner_id=? AND id=? AND archived_at IS NULL
            """,required(title,240,"Title"),normalize(type,TYPES,"material type"),clean(author),clean(description),clean(url),clean(edition),clean(language),clean(notes),owner,id);
        return get(owner,id);
    }
    @Transactional
    public void archive(UUID owner,UUID id) { get(owner,id); jdbc.update("UPDATE app.study_material SET archived_at=now(),updated_at=now() WHERE owner_id=? AND id=?",owner,id); }
    @Transactional
    public void reactivate(UUID owner,UUID id) {
        int n=jdbc.update("UPDATE app.study_material SET archived_at=NULL,updated_at=now() WHERE owner_id=? AND id=? AND archived_at IS NOT NULL",owner,id);
        if(n==0 && jdbc.queryForObject("SELECT COUNT(*) FROM app.study_material WHERE owner_id=? AND id=?",Integer.class,owner,id)==0)
            throw new EntityNotFoundException("Study material not found");
    }
    @Transactional
    public void associateContent(UUID owner,UUID content,UUID material,String role,Integer order,String note) {
        requireContent(owner,content); get(owner,material); String r=normalize(role==null?"COMPLEMENTARY":role,ROLES,"association role");
        jdbc.update("""
            INSERT INTO app.content_material(owner_id,content_id,material_id,role,sequence_order,recommendation_note,created_at)
            VALUES (?,?,?,?,?,?,now())
            ON CONFLICT(owner_id,content_id,material_id) DO UPDATE SET role=EXCLUDED.role,sequence_order=EXCLUDED.sequence_order,
              recommendation_note=EXCLUDED.recommendation_note,removed_at=NULL
            """,owner,content,material,r,order==null?0:order,clean(note));
    }
    @Transactional
    public void removeContentAssociation(UUID owner,UUID content,UUID material) {
        requireContent(owner,content); jdbc.update("UPDATE app.content_material SET removed_at=now() WHERE owner_id=? AND content_id=? AND material_id=? AND removed_at IS NULL",owner,content,material);
    }
    @Transactional(readOnly=true)
    public List<Association> byContent(UUID owner,UUID content) {
        requireContent(owner,content);
        return jdbc.query("""
            SELECT m.id,cm.content_id,NULL::uuid AS depth_id,cm.role,cm.sequence_order,cm.recommendation_note,m.title,m.material_type
            FROM app.content_material cm JOIN app.study_material m ON m.id=cm.material_id AND m.owner_id=cm.owner_id
            WHERE cm.owner_id=? AND cm.content_id=? AND cm.removed_at IS NULL AND m.archived_at IS NULL ORDER BY cm.sequence_order,m.title
            """,this::mapAssociation,owner,content);
    }
    @Transactional
    public void associateDepth(UUID owner,UUID depth,UUID material,String role,Integer order,String note) {
        requireDepth(owner,depth); get(owner,material); String r=normalize(role==null?"COMPLEMENTARY":role,ROLES,"association role");
        jdbc.update("""
            INSERT INTO app.depth_material(owner_id,depth_id,material_id,role,sequence_order,recommendation_note,created_at)
            VALUES (?,?,?,?,?,?,now())
            ON CONFLICT(owner_id,depth_id,material_id) DO UPDATE SET role=EXCLUDED.role,sequence_order=EXCLUDED.sequence_order,
              recommendation_note=EXCLUDED.recommendation_note,removed_at=NULL
            """,owner,depth,material,r,order==null?0:order,clean(note));
    }
    @Transactional
    public void removeDepthAssociation(UUID owner,UUID depth,UUID material) {
        requireDepth(owner,depth); jdbc.update("UPDATE app.depth_material SET removed_at=now() WHERE owner_id=? AND depth_id=? AND material_id=? AND removed_at IS NULL",owner,depth,material);
    }
    @Transactional(readOnly=true)
    public List<Association> byDepth(UUID owner,UUID depth) {
        requireDepth(owner,depth);
        return jdbc.query("""
            SELECT m.id,NULL::uuid AS content_id,dm.depth_id,dm.role,dm.sequence_order,dm.recommendation_note,m.title,m.material_type
            FROM app.depth_material dm JOIN app.study_material m ON m.id=dm.material_id AND m.owner_id=dm.owner_id
            WHERE dm.owner_id=? AND dm.depth_id=? AND dm.removed_at IS NULL AND m.archived_at IS NULL ORDER BY dm.sequence_order,m.title
            """,this::mapAssociation,owner,depth);
    }
    @Transactional
    public Progress updateProgress(UUID owner,UUID material,String status,Integer percent,UUID content) {
        get(owner,material);
        if(content==null) {
            jdbc.update("""
                INSERT INTO app.material_progress(owner_id,material_id,status,progress_percent,updated_at) VALUES (?,?,?,?,now())
                ON CONFLICT(owner_id,material_id) DO UPDATE SET status=EXCLUDED.status,progress_percent=EXCLUDED.progress_percent,updated_at=now()
                """,owner,material,validateStatus(status,percent),percent);
            return globalProgress(owner,material);
        }
        requireContent(owner,content);
        jdbc.update("""
            INSERT INTO app.content_material_progress(owner_id,content_id,material_id,status,progress_percent,updated_at) VALUES (?,?,?,?,?,now())
            ON CONFLICT(owner_id,content_id,material_id) DO UPDATE SET status=EXCLUDED.status,progress_percent=EXCLUDED.progress_percent,updated_at=now()
            """,owner,content,material,validateStatus(status,percent),percent);
        return contentProgress(owner,content,material);
    }
    @Transactional(readOnly=true)
    public Progress globalProgress(UUID owner,UUID material) {
        get(owner,material);
        return jdbc.query("SELECT status,progress_percent,updated_at FROM app.material_progress WHERE owner_id=? AND material_id=?",
            (rs,n)->new Progress(rs.getString(1),rs.getInt(2),rs.getTimestamp(3).toInstant()),owner,material)
            .stream().findFirst().orElse(new Progress("NOT_STARTED",0,null));
    }
    @Transactional(readOnly=true)
    public Progress contentProgress(UUID owner,UUID content,UUID material) {
        requireContent(owner,content); get(owner,material);
        return jdbc.query("SELECT status,progress_percent,updated_at FROM app.content_material_progress WHERE owner_id=? AND content_id=? AND material_id=?",
            (rs,n)->new Progress(rs.getString(1),rs.getInt(2),rs.getTimestamp(3).toInstant()),owner,content,material)
            .stream().findFirst().orElse(new Progress("NOT_STARTED",0,null));
    }
    private String validateStatus(String status,Integer percent) {
        if(percent==null||percent<0||percent>100) throw bad("Progress must be between 0 and 100");
        String s=normalize(status,Set.of("NOT_STARTED","IN_PROGRESS","COMPLETED"),"progress status");
        if((s.equals("NOT_STARTED")&&percent!=0)||(s.equals("IN_PROGRESS")&&(percent<1||percent>99))||(s.equals("COMPLETED")&&percent!=100))
            throw bad("Progress status and percentage are inconsistent");
        return s;
    }
    private void requireContent(UUID owner,UUID id) {
        Integer n=jdbc.queryForObject("SELECT COUNT(*) FROM app.learning_content WHERE owner_id=? AND id=? AND archived_at IS NULL",Integer.class,owner,id);
        if(n==null||n==0) throw new EntityNotFoundException("Learning content not found");
    }
    private void requireDepth(UUID owner,UUID id) {
        Integer n=jdbc.queryForObject("SELECT COUNT(*) FROM app.content_depth WHERE owner_id=? AND id=?",Integer.class,owner,id);
        if(n==null||n==0) throw new EntityNotFoundException("Content depth not found");
    }
    private Material map(ResultSet rs,int n)throws SQLException {
        return new Material(rs.getObject("id",UUID.class),rs.getString("title"),rs.getString("material_type"),rs.getString("author_organization"),
            rs.getString("description"),rs.getString("external_url"),rs.getString("edition_version"),rs.getString("language_code"),rs.getString("notes"),
            rs.getTimestamp("created_at").toInstant(),rs.getTimestamp("updated_at").toInstant());
    }
    private Association mapAssociation(ResultSet rs,int n)throws SQLException {
        return new Association(rs.getObject("id",UUID.class),rs.getObject("content_id",UUID.class),rs.getObject("depth_id",UUID.class),
            rs.getString("role"),rs.getInt("sequence_order"),rs.getString("recommendation_note"),rs.getString("title"),rs.getString("material_type"));
    }
    private String normalize(String value,Set<String> allowed,String field) {
        String v=value==null?"":value.trim().toUpperCase();
        if(!allowed.contains(v)) throw bad("Unsupported "+field); return v;
    }
    private String required(String value,int max,String field) {
        if(value==null||value.isBlank()||value.trim().length()>max) throw bad(field+" is required (max "+max+" characters)");
        return value.trim();
    }
    private String clean(String value) { return value==null||value.isBlank()?null:value.trim(); }
    private ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST,message); }
}
