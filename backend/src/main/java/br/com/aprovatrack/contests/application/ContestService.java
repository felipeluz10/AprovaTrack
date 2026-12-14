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
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class ContestService {
    private static final Set<String> STATUSES=Set.of("IN_STUDY","NOTICE_PUBLISHED","APPLICATIONS_OPEN","EXAM_SCHEDULED","COMPLETED","CANCELED");
    private static final Set<String> ITEM_TYPES=Set.of("DISCIPLINE","SECTION","TOPIC","SUBTOPIC","OTHER");
    private final JdbcTemplate jdbc;
    public ContestService(JdbcTemplate jdbc){this.jdbc=jdbc;}

    public record Contest(UUID id,String name,String organization,String positionTitle,String examiningBoard,String sphere,
        String location,String administrativeStatus,int strategicPriority,boolean primary,Instant createdAt,Instant updatedAt){}
    public record Notice(UUID id,UUID contestId,String title,String noticeNumber,Integer publicationYear,String sourceUrl,String notes){}
    public record Version(UUID id,UUID noticeId,int versionNumber,String versionLabel,LocalDate publicationDate,String sourceUrl,
        String notes,String status,Instant createdAt,Instant publishedAt){}
    public record Item(UUID id,UUID versionId,UUID parentItemId,String stableKey,String itemType,String originalText,
        BigDecimal weight,int sequenceOrder){}
    public record Difference(String changeType,String stableKey,String beforeText,String afterText,String itemType){}

    @Transactional(readOnly=true)
    public List<Contest> list(UUID owner,boolean includeArchived){
        return jdbc.query("""
            SELECT id,name,organization,position_title,examining_board,sphere,location,administrative_status,
              strategic_priority,is_primary,created_at,updated_at FROM app.contest
            WHERE owner_id=? AND (?=TRUE OR archived_at IS NULL) ORDER BY is_primary DESC,strategic_priority,name
            """,this::mapContest,owner,includeArchived);
    }
    @Transactional(readOnly=true)
    public Contest get(UUID owner,UUID id){return jdbc.query("""
        SELECT id,name,organization,position_title,examining_board,sphere,location,administrative_status,
          strategic_priority,is_primary,created_at,updated_at FROM app.contest
        WHERE owner_id=? AND id=? AND archived_at IS NULL
        """,this::mapContest,owner,id).stream().findFirst().orElseThrow(()->notFound("Contest not found"));}
    @Transactional
    public Contest create(UUID owner,String name,String organization,String position,String board,String sphere,String location,String status,Integer priority,boolean primary){
        String n=required(name,240,"Contest name"); String s=normalize(status==null?"IN_STUDY":status,STATUSES,"administrative status");
        int p=priority==null?3:priority;if(p<1||p>5)throw bad("Priority must be between 1 and 5");
        if(primary) jdbc.update("UPDATE app.contest SET is_primary=FALSE,updated_at=now() WHERE owner_id=? AND archived_at IS NULL",owner);
        UUID id=UUID.randomUUID();Timestamp now=Timestamp.from(Instant.now());
        jdbc.update("""
          INSERT INTO app.contest(id,owner_id,name,organization,position_title,examining_board,sphere,location,administrative_status,
            strategic_priority,is_primary,created_at,updated_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)
          """,id,owner,n,clean(organization),clean(position),clean(board),clean(sphere),clean(location),s,p,primary,now,now);
        return get(owner,id);
    }
    @Transactional
    public Contest update(UUID owner,UUID id,String name,String organization,String position,String board,String sphere,String location,String status,Integer priority){
        get(owner,id);String s=normalize(status,STATUSES,"administrative status");int p=priority==null?3:priority;
        if(p<1||p>5)throw bad("Priority must be between 1 and 5");
        jdbc.update("""
          UPDATE app.contest SET name=?,organization=?,position_title=?,examining_board=?,sphere=?,location=?,
          administrative_status=?,strategic_priority=?,updated_at=now() WHERE owner_id=? AND id=?
          """,required(name,240,"Contest name"),clean(organization),clean(position),clean(board),clean(sphere),clean(location),s,p,owner,id);
        return get(owner,id);
    }
    @Transactional
    public void setPrimary(UUID owner,UUID id){
        get(owner,id);jdbc.update("UPDATE app.contest SET is_primary=FALSE,updated_at=now() WHERE owner_id=? AND archived_at IS NULL",owner);
        jdbc.update("UPDATE app.contest SET is_primary=TRUE,updated_at=now() WHERE owner_id=? AND id=?",owner,id);
    }
    @Transactional
    public void archive(UUID owner,UUID id){get(owner,id);jdbc.update("UPDATE app.contest SET archived_at=now(),is_primary=FALSE,updated_at=now() WHERE owner_id=? AND id=?",owner,id);}
    @Transactional
    public void reactivate(UUID owner,UUID id){
        int n=jdbc.update("UPDATE app.contest SET archived_at=NULL,updated_at=now() WHERE owner_id=? AND id=? AND archived_at IS NOT NULL",owner,id);
        if(n==0&&jdbc.queryForObject("SELECT COUNT(*) FROM app.contest WHERE owner_id=? AND id=?",Integer.class,owner,id)==0)throw notFound("Contest not found");
    }
    @Transactional
    public Notice createNotice(UUID owner,UUID contest,String title,String number,Integer year,String url,String notes){
        get(owner,contest);UUID id=UUID.randomUUID();Timestamp now=Timestamp.from(Instant.now());
        jdbc.update("INSERT INTO app.notice(id,owner_id,contest_id,title,notice_number,publication_year,source_url,notes,created_at,updated_at) VALUES (?,?,?,?,?,?,?,?,?,?)",
            id,owner,contest,required(title,240,"Notice title"),clean(number),year==null?null:year.shortValue(),clean(url),clean(notes),now,now);
        return getNotice(owner,id);
    }
    @Transactional(readOnly=true)
    public List<Notice> notices(UUID owner,UUID contest){get(owner,contest);return jdbc.query("""
        SELECT id,contest_id,title,notice_number,publication_year,source_url,notes FROM app.notice
        WHERE owner_id=? AND contest_id=? ORDER BY publication_year DESC NULLS LAST,title
        """,this::mapNotice,owner,contest);}
    @Transactional(readOnly=true)
    public Notice getNotice(UUID owner,UUID id){return jdbc.query("SELECT id,contest_id,title,notice_number,publication_year,source_url,notes FROM app.notice WHERE owner_id=? AND id=?",
        this::mapNotice,owner,id).stream().findFirst().orElseThrow(()->notFound("Notice not found"));}
    @Transactional
    public Version createVersion(UUID owner,UUID notice,String label,LocalDate publicationDate,String sourceUrl,String notes){
        getNotice(owner,notice);
        Integer next=jdbc.queryForObject("SELECT COALESCE(MAX(version_number),0)+1 FROM app.notice_version WHERE owner_id=? AND notice_id=?",Integer.class,owner,notice);
        UUID id=UUID.randomUUID();Timestamp now=Timestamp.from(Instant.now());
        jdbc.update("""
          INSERT INTO app.notice_version(id,owner_id,notice_id,version_number,version_label,publication_date,source_url,notes,status,created_at)
          VALUES (?,?,?,?,?,?,?,?, 'DRAFT',?)
          """,id,owner,notice,next,clean(label),publicationDate,clean(sourceUrl),clean(notes),now);
        return getVersion(owner,id);
    }
    @Transactional(readOnly=true)
    public List<Version> versions(UUID owner,UUID notice){getNotice(owner,notice);return jdbc.query("""
        SELECT id,notice_id,version_number,version_label,publication_date,source_url,notes,status,created_at,published_at
        FROM app.notice_version WHERE owner_id=? AND notice_id=? ORDER BY version_number DESC
        """,this::mapVersion,owner,notice);}
    @Transactional(readOnly=true)
    public Version getVersion(UUID owner,UUID id){return jdbc.query("""
        SELECT id,notice_id,version_number,version_label,publication_date,source_url,notes,status,created_at,published_at
        FROM app.notice_version WHERE owner_id=? AND id=?
        """,this::mapVersion,owner,id).stream().findFirst().orElseThrow(()->notFound("Notice version not found"));}
    @Transactional
    public Item addItem(UUID owner,UUID version,UUID parent,String stableKey,String type,String text,BigDecimal weight,Integer order){
        Version v=getVersion(owner,version);ensureDraft(v);
        if(parent!=null){Item p=getItem(owner,version,parent);if(p==null)throw notFound("Parent item not found");}
        String t=normalize(type==null?"TOPIC":type,ITEM_TYPES,"item type");
        if(text==null||text.isBlank())throw bad("Item text is required");
        if(weight!=null&&weight.signum()<0)throw bad("Weight cannot be negative");
        UUID id=UUID.randomUUID();
        jdbc.update("""
          INSERT INTO app.notice_item(id,owner_id,version_id,parent_item_id,stable_key,item_type,original_text,weight,sequence_order,created_at,updated_at)
          VALUES (?,?,?,?,?,?,?,?,?,now(),now())
          """,id,owner,version,parent,clean(stableKey),t,text.trim(),weight,order==null?0:order);
        return getItem(owner,version,id);
    }
    @Transactional
    public Item updateItem(UUID owner,UUID version,UUID item,String stableKey,String type,String text,BigDecimal weight,Integer order){
        Version v=getVersion(owner,version);ensureDraft(v);getItem(owner,version,item);
        String t=normalize(type,ITEM_TYPES,"item type");if(text==null||text.isBlank())throw bad("Item text is required");
        if(weight!=null&&weight.signum()<0)throw bad("Weight cannot be negative");
        jdbc.update("""
          UPDATE app.notice_item SET stable_key=?,item_type=?,original_text=?,weight=?,sequence_order=?,updated_at=now()
          WHERE owner_id=? AND version_id=? AND id=?
          """,clean(stableKey),t,text.trim(),weight,order==null?0:order,owner,version,item);
        return getItem(owner,version,item);
    }
    @Transactional
    public void deleteItem(UUID owner,UUID version,UUID item){
        Version v=getVersion(owner,version);ensureDraft(v);getItem(owner,version,item);
        Integer children=jdbc.queryForObject("SELECT COUNT(*) FROM app.notice_item WHERE owner_id=? AND version_id=? AND parent_item_id=?",Integer.class,owner,version,item);
        if(children!=null&&children>0)throw new ResponseStatusException(HttpStatus.CONFLICT,"Move or remove child items before deleting this item");
        jdbc.update("DELETE FROM app.notice_item WHERE owner_id=? AND version_id=? AND id=?",owner,version,item);
    }
    @Transactional(readOnly=true)
    public List<Item> items(UUID owner,UUID version){
        getVersion(owner,version);return jdbc.query("""
          SELECT id,version_id,parent_item_id,stable_key,item_type,original_text,weight,sequence_order FROM app.notice_item
          WHERE owner_id=? AND version_id=? ORDER BY sequence_order,id
          """,this::mapItem,owner,version);
    }
    @Transactional
    public Version publish(UUID owner,UUID version){
        Version v=getVersion(owner,version);ensureDraft(v);
        Integer count=jdbc.queryForObject("SELECT COUNT(*) FROM app.notice_item WHERE owner_id=? AND version_id=?",Integer.class,owner,version);
        if(count==null||count==0)throw bad("A notice version must contain at least one item before publishing");
        jdbc.update("UPDATE app.notice_version SET status='PUBLISHED',published_at=now() WHERE owner_id=? AND id=?",owner,version);
        return getVersion(owner,version);
    }
    @Transactional(readOnly=true)
    public List<Difference> compare(UUID owner,UUID before,UUID after){
        Version a=getVersion(owner,before),b=getVersion(owner,after);
        if(!a.noticeId().equals(b.noticeId()))throw bad("Versions must belong to the same notice");
        if(!a.status().equals("PUBLISHED")||!b.status().equals("PUBLISHED"))throw bad("Only published versions can be compared");
        List<Item> old=items(owner,before),now=items(owner,after);
        var oldKeys=old.stream().filter(i->i.stableKey()!=null).collect(java.util.stream.Collectors.toMap(Item::stableKey,i->i));
        var newKeys=now.stream().filter(i->i.stableKey()!=null).collect(java.util.stream.Collectors.toMap(Item::stableKey,i->i));
        java.util.ArrayList<Difference> diffs=new java.util.ArrayList<>();
        for(Item i:old){if(i.stableKey()==null)diffs.add(new Difference("REMOVED",null,i.originalText(),null,i.itemType()));
            else if(!newKeys.containsKey(i.stableKey()))diffs.add(new Difference("REMOVED",i.stableKey(),i.originalText(),null,i.itemType()));
            else {Item n=newKeys.get(i.stableKey());if(!i.originalText().equals(n.originalText())||!i.itemType().equals(n.itemType())||!java.util.Objects.equals(i.weight(),n.weight()))
                diffs.add(new Difference("CHANGED",i.stableKey(),i.originalText(),n.originalText(),n.itemType()));}}
        for(Item i:now)if(i.stableKey()==null||!oldKeys.containsKey(i.stableKey()))diffs.add(new Difference("ADDED",i.stableKey(),null,i.originalText(),i.itemType()));
        return List.copyOf(diffs);
    }
    private Item getItem(UUID owner,UUID version,UUID id){return jdbc.query("""
      SELECT id,version_id,parent_item_id,stable_key,item_type,original_text,weight,sequence_order FROM app.notice_item
      WHERE owner_id=? AND version_id=? AND id=?
      """,this::mapItem,owner,version,id).stream().findFirst().orElseThrow(()->notFound("Notice item not found"));}
    private void ensureDraft(Version v){if(!v.status().equals("DRAFT"))throw new ResponseStatusException(HttpStatus.CONFLICT,"Published notice versions are immutable");}
    private Contest mapContest(ResultSet r,int n)throws SQLException{return new Contest(r.getObject("id",UUID.class),r.getString("name"),r.getString("organization"),r.getString("position_title"),r.getString("examining_board"),r.getString("sphere"),r.getString("location"),r.getString("administrative_status"),r.getInt("strategic_priority"),r.getBoolean("is_primary"),r.getTimestamp("created_at").toInstant(),r.getTimestamp("updated_at").toInstant());}
    private Notice mapNotice(ResultSet r,int n)throws SQLException{Number year=(Number)r.getObject("publication_year");return new Notice(r.getObject("id",UUID.class),r.getObject("contest_id",UUID.class),r.getString("title"),r.getString("notice_number"),year==null?null:year.intValue(),r.getString("source_url"),r.getString("notes"));}
    private Version mapVersion(ResultSet r,int n)throws SQLException{return new Version(r.getObject("id",UUID.class),r.getObject("notice_id",UUID.class),r.getInt("version_number"),r.getString("version_label"),r.getObject("publication_date",LocalDate.class),r.getString("source_url"),r.getString("notes"),r.getString("status"),r.getTimestamp("created_at").toInstant(),r.getTimestamp("published_at")==null?null:r.getTimestamp("published_at").toInstant());}
    private Item mapItem(ResultSet r,int n)throws SQLException{return new Item(r.getObject("id",UUID.class),r.getObject("version_id",UUID.class),r.getObject("parent_item_id",UUID.class),r.getString("stable_key"),r.getString("item_type"),r.getString("original_text"),r.getBigDecimal("weight"),r.getInt("sequence_order"));}
    private String normalize(String s,Set<String> allowed,String field){String v=s==null?"":s.trim().toUpperCase();if(!allowed.contains(v))throw bad("Unsupported "+field);return v;}
    private String required(String s,int max,String field){if(s==null||s.isBlank()||s.trim().length()>max)throw bad(field+" is required (max "+max+" characters)");return s.trim();}
    private String clean(String s){return s==null||s.isBlank()?null:s.trim();}
    private ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
    private EntityNotFoundException notFound(String m){return new EntityNotFoundException(m);}
}
