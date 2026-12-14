package br.com.aprovatrack.contests.application;

import jakarta.persistence.EntityNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class NoticeMappingService {
    private static final Set<String> STATUSES=Set.of("SUGGESTED","CONFIRMED","REJECTED");
    private static final Set<String> ORIGINS=Set.of("MANUAL","SYSTEM");
    private final JdbcTemplate jdbc;
    public NoticeMappingService(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public record Mapping(UUID id,UUID noticeVersionId,UUID noticeItemId,UUID contentId,UUID requiredDepthId,
        BigDecimal importanceWeight,String status,String origin,BigDecimal confidence,String notes,String contentName,
        String itemText,Instant createdAt,Instant updatedAt){}

    @Transactional
    public Mapping create(UUID owner,UUID version,UUID item,UUID content,UUID depth,BigDecimal importance,
            String status,String origin,BigDecimal confidence,String notes){
        requireItem(owner,version,item);requireContent(owner,content);validateDepth(owner,content,depth);
        validateNumbers(importance,confidence);
        String s=normalize(status==null?"CONFIRMED":status,STATUSES,"mapping status");
        String o=normalize(origin==null?"MANUAL":origin,ORIGINS,"mapping origin");
        if(o.equals("MANUAL")&&s.equals("SUGGESTED")) throw bad("Manual mappings must be confirmed or rejected");
        UUID id=UUID.randomUUID();Timestamp now=Timestamp.from(Instant.now());
        jdbc.update("""
          INSERT INTO app.notice_item_content_mapping(id,owner_id,notice_version_id,notice_item_id,content_id,required_depth_id,
            importance_weight,mapping_status,mapping_origin,confidence,notes,created_at,updated_at)
          VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)
          """,id,owner,version,item,content,depth,importance,s,o,confidence,clean(notes),now,now);
        return get(owner,id);
    }
    @Transactional(readOnly=true)
    public Mapping get(UUID owner,UUID id){return jdbc.query(select()+" WHERE m.owner_id=? AND m.id=?",this::map,owner,id)
        .stream().findFirst().orElseThrow(()->notFound("Mapping not found"));}
    @Transactional(readOnly=true)
    public List<Mapping> byItem(UUID owner,UUID version,UUID item){
        requireItem(owner,version,item);
        return jdbc.query(select()+" WHERE m.owner_id=? AND m.notice_version_id=? AND m.notice_item_id=? ORDER BY c.name,m.id",this::map,owner,version,item);
    }
    @Transactional(readOnly=true)
    public List<Mapping> byVersion(UUID owner,UUID version){
        requireVersion(owner,version);
        return jdbc.query(select()+" WHERE m.owner_id=? AND m.notice_version_id=? ORDER BY m.notice_item_id,c.name",this::map,owner,version);
    }
    @Transactional(readOnly=true)
    public List<Mapping> byContent(UUID owner,UUID content){
        requireContent(owner,content);
        return jdbc.query(select()+" WHERE m.owner_id=? AND m.content_id=? ORDER BY m.created_at DESC",this::map,owner,content);
    }
    @Transactional
    public Mapping update(UUID owner,UUID id,UUID content,UUID depth,BigDecimal importance,String status,String origin,BigDecimal confidence,String notes){
        Mapping current=get(owner,id);requireContent(owner,content);validateDepth(owner,content,depth);validateNumbers(importance,confidence);
        String s=normalize(status,STATUSES,"mapping status"),o=normalize(origin,ORIGINS,"mapping origin");
        if(o.equals("MANUAL")&&s.equals("SUGGESTED"))throw bad("Manual mappings must be confirmed or rejected");
        jdbc.update("""
          UPDATE app.notice_item_content_mapping SET content_id=?,required_depth_id=?,importance_weight=?,mapping_status=?,
            mapping_origin=?,confidence=?,notes=?,updated_at=now() WHERE owner_id=? AND id=?
          """,content,depth,importance,s,o,confidence,clean(notes),owner,id);
        return get(owner,id);
    }
    @Transactional
    public void delete(UUID owner,UUID id){get(owner,id);jdbc.update("DELETE FROM app.notice_item_content_mapping WHERE owner_id=? AND id=?",owner,id);}
    private String select(){return """
        SELECT m.id,m.notice_version_id,m.notice_item_id,m.content_id,m.required_depth_id,m.importance_weight,
          m.mapping_status,m.mapping_origin,m.confidence,m.notes,c.name,i.original_text,m.created_at,m.updated_at
        FROM app.notice_item_content_mapping m
        JOIN app.learning_content c ON c.id=m.content_id AND c.owner_id=m.owner_id
        JOIN app.notice_item i ON i.id=m.notice_item_id AND i.version_id=m.notice_version_id AND i.owner_id=m.owner_id
        """;}
    private void requireVersion(UUID owner,UUID id){Integer n=jdbc.queryForObject("SELECT COUNT(*) FROM app.notice_version WHERE owner_id=? AND id=?",Integer.class,owner,id);if(n==null||n==0)throw notFound("Notice version not found");}
    private void requireItem(UUID owner,UUID version,UUID item){Integer n=jdbc.queryForObject("SELECT COUNT(*) FROM app.notice_item WHERE owner_id=? AND version_id=? AND id=?",Integer.class,owner,version,item);if(n==null||n==0)throw notFound("Notice item not found");}
    private void requireContent(UUID owner,UUID id){Integer n=jdbc.queryForObject("SELECT COUNT(*) FROM app.learning_content WHERE owner_id=? AND id=? AND archived_at IS NULL",Integer.class,owner,id);if(n==null||n==0)throw notFound("Learning content not found");}
    private void validateDepth(UUID owner,UUID content,UUID depth){if(depth==null)return;Integer n=jdbc.queryForObject("SELECT COUNT(*) FROM app.content_depth WHERE owner_id=? AND content_id=? AND id=?",Integer.class,owner,content,depth);if(n==null||n==0)throw bad("Required depth must belong to the mapped content");}
    private void validateNumbers(BigDecimal importance,BigDecimal confidence){
        if(importance!=null&&importance.signum()<0)throw bad("Importance weight cannot be negative");
        if(confidence!=null&&(confidence.compareTo(BigDecimal.ZERO)<0||confidence.compareTo(BigDecimal.ONE)>0))throw bad("Confidence must be between 0 and 1");
    }
    private Mapping map(ResultSet r,int n)throws SQLException{return new Mapping(r.getObject("id",UUID.class),r.getObject("notice_version_id",UUID.class),
        r.getObject("notice_item_id",UUID.class),r.getObject("content_id",UUID.class),r.getObject("required_depth_id",UUID.class),
        r.getBigDecimal("importance_weight"),r.getString("mapping_status"),r.getString("mapping_origin"),r.getBigDecimal("confidence"),
        r.getString("notes"),r.getString("name"),r.getString("original_text"),r.getTimestamp("created_at").toInstant(),r.getTimestamp("updated_at").toInstant());}
    private String normalize(String v,Set<String> allowed,String field){String s=v==null?"":v.trim().toUpperCase();if(!allowed.contains(s))throw bad("Unsupported "+field);return s;}
    private String clean(String v){return v==null||v.isBlank()?null:v.trim();}
    private ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
    private EntityNotFoundException notFound(String m){return new EntityNotFoundException(m);}
}
