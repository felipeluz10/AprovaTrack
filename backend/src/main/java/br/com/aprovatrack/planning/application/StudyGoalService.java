package br.com.aprovatrack.planning.application;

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
public class StudyGoalService {
    private static final Set<String> TYPES=Set.of("TIME","CONTENT","ACTIVITY","PERFORMANCE");
    private static final Set<String> PERIODS=Set.of("DAILY","WEEKLY","CUSTOM");
    private static final Set<String> STATUSES=Set.of("ACTIVE","PAUSED","COMPLETED","CANCELED");
    public record Goal(UUID id,UUID parentGoalId,UUID contestId,UUID disciplineId,UUID contentId,String title,String description,
        String type,String periodType,LocalDate startDate,LocalDate endDate,BigDecimal targetValue,String unit,String status,
        BigDecimal currentProgress,BigDecimal completionPercent){}
    public record Progress(UUID id,UUID goalId,Instant measuredAt,BigDecimal measuredValue,String note){}
    private final JdbcTemplate jdbc;
    public StudyGoalService(JdbcTemplate jdbc){this.jdbc=jdbc;}

    @Transactional(readOnly=true)
    public List<Goal> list(UUID owner,String status,UUID contest,UUID discipline,UUID content){
        String s=status==null||status.isBlank()?null:normalize(status,STATUSES,"goal status");
        return jdbc.query(select()+"""
          WHERE g.owner_id=? AND g.archived_at IS NULL AND (CAST(? AS VARCHAR) IS NULL OR g.status=?)
            AND (CAST(? AS UUID) IS NULL OR g.contest_id=CAST(? AS UUID))
            AND (CAST(? AS UUID) IS NULL OR g.discipline_id=CAST(? AS UUID))
            AND (CAST(? AS UUID) IS NULL OR g.content_id=CAST(? AS UUID))
          GROUP BY g.id ORDER BY g.start_date,g.created_at,g.title
          """,this::map,owner,s,s,contest,contest,discipline,discipline,content,content);
    }
    @Transactional(readOnly=true)
    public Goal get(UUID owner,UUID id){return jdbc.query(select()+" WHERE g.owner_id=? AND g.id=? AND g.archived_at IS NULL GROUP BY g.id",this::map,owner,id)
        .stream().findFirst().orElseThrow(()->notFound("Study goal not found"));}
    @Transactional
    public Goal create(UUID owner,UUID parent,UUID contest,UUID discipline,UUID content,String title,String description,
        String type,String period,LocalDate start,LocalDate end,BigDecimal target,String unit){
        validateFields(title,type,period,start,end,target,unit);
        if(parent!=null)get(owner,parent);
        if(contest!=null)requireExists("app.contest",owner,contest,true);
        if(discipline!=null)requireExists("app.discipline",owner,discipline,true);
        if(content!=null)requireExists("app.learning_content",owner,content,true);
        UUID id=UUID.randomUUID();Timestamp now=Timestamp.from(Instant.now());
        jdbc.update("""
          INSERT INTO app.study_goal(id,owner_id,parent_goal_id,contest_id,discipline_id,content_id,title,description,
            goal_type,period_type,start_date,end_date,target_value,unit,status,created_at,updated_at)
          VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?, 'ACTIVE',?,?)
          """,id,owner,parent,contest,discipline,content,title.trim(),clean(description),type,period,start,end,target,unit,now,now);
        return get(owner,id);
    }
    @Transactional
    public Goal update(UUID owner,UUID id,UUID contest,UUID discipline,UUID content,String title,String description,
        String type,String period,LocalDate start,LocalDate end,BigDecimal target,String unit,String status){
        get(owner,id);validateFields(title,type,period,start,end,target,unit);String s=normalize(status,STATUSES,"goal status");
        if(contest!=null)requireExists("app.contest",owner,contest,true);
        if(discipline!=null)requireExists("app.discipline",owner,discipline,true);
        if(content!=null)requireExists("app.learning_content",owner,content,true);
        jdbc.update("""
          UPDATE app.study_goal SET contest_id=?,discipline_id=?,content_id=?,title=?,description=?,goal_type=?,period_type=?,
            start_date=?,end_date=?,target_value=?,unit=?,status=?,updated_at=now() WHERE owner_id=? AND id=?
          """,contest,discipline,content,title.trim(),clean(description),type,period,start,end,target,unit,s,owner,id);
        return get(owner,id);
    }
    @Transactional
    public void archive(UUID owner,UUID id){get(owner,id);jdbc.update("UPDATE app.study_goal SET archived_at=now(),updated_at=now() WHERE owner_id=? AND id=?",owner,id);}
    @Transactional(readOnly=true)
    public List<Goal> children(UUID owner,UUID id){get(owner,id);return jdbc.query(select()+" WHERE g.owner_id=? AND g.parent_goal_id=? AND g.archived_at IS NULL GROUP BY g.id ORDER BY g.start_date,g.title",this::map,owner,id);}
    @Transactional
    public Progress addProgress(UUID owner,UUID goal,BigDecimal value,String note,Instant measuredAt){
        Goal g=get(owner,goal);if(!g.status().equals("ACTIVE"))throw bad("Only active goals accept progress measurements");
        if(value==null||value.signum()<=0)throw bad("Progress value must be positive");
        if(g.type().equals("PERFORMANCE")&&value.compareTo(BigDecimal.valueOf(100))>0)throw bad("Performance progress cannot exceed 100 percent");
        Instant when=measuredAt==null?Instant.now():measuredAt;
        if(when.isBefore(g.startDate().atStartOfDay(java.time.ZoneOffset.UTC).toInstant())||when.isAfter(g.endDate().plusDays(1).atStartOfDay(java.time.ZoneOffset.UTC).toInstant()))
            throw bad("Measurement date must fall within the goal period");
        UUID id=UUID.randomUUID();jdbc.update("""
          INSERT INTO app.study_goal_progress(id,owner_id,goal_id,measured_at,measured_value,note,created_at)
          VALUES (?,?,?,?,?,?,now())
          """,id,owner,goal,Timestamp.from(when),value,clean(note));
        return jdbc.queryForObject("SELECT id,goal_id,measured_at,measured_value,note FROM app.study_goal_progress WHERE owner_id=? AND id=?",
            this::mapProgress,owner,id);
    }
    @Transactional(readOnly=true)
    public List<Progress> progressHistory(UUID owner,UUID goal){get(owner,goal);return jdbc.query("""
      SELECT id,goal_id,measured_at,measured_value,note FROM app.study_goal_progress
      WHERE owner_id=? AND goal_id=? ORDER BY measured_at,id
      """,this::mapProgress,owner,goal);}
    private String select(){return """
      SELECT g.id,g.parent_goal_id,g.contest_id,g.discipline_id,g.content_id,g.title,g.description,g.goal_type,g.period_type,
        g.start_date,g.end_date,g.target_value,g.unit,g.status,
        COALESCE(SUM(CASE WHEN g.goal_type IN ('TIME','CONTENT','ACTIVITY') THEN p.measured_value ELSE 0 END),0) AS summed_progress,
        COALESCE((SELECT p2.measured_value FROM app.study_goal_progress p2 WHERE p2.owner_id=g.owner_id AND p2.goal_id=g.id
          ORDER BY p2.measured_at DESC,p2.id DESC LIMIT 1),0) AS latest_progress
      FROM app.study_goal g LEFT JOIN app.study_goal_progress p ON p.goal_id=g.id AND p.owner_id=g.owner_id
      """;}
    private Goal map(ResultSet r,int n)throws SQLException{
        BigDecimal current=r.getString("goal_type").equals("PERFORMANCE")?r.getBigDecimal("latest_progress"):r.getBigDecimal("summed_progress");
        BigDecimal percent=current.multiply(BigDecimal.valueOf(100)).divide(r.getBigDecimal("target_value"),2,java.math.RoundingMode.HALF_UP);
        return new Goal(r.getObject("id",UUID.class),r.getObject("parent_goal_id",UUID.class),r.getObject("contest_id",UUID.class),
            r.getObject("discipline_id",UUID.class),r.getObject("content_id",UUID.class),r.getString("title"),r.getString("description"),
            r.getString("goal_type"),r.getString("period_type"),r.getObject("start_date",LocalDate.class),r.getObject("end_date",LocalDate.class),
            r.getBigDecimal("target_value"),r.getString("unit"),r.getString("status"),current,percent);
    }
    private Progress mapProgress(ResultSet r,int n)throws SQLException{return new Progress(r.getObject("id",UUID.class),r.getObject("goal_id",UUID.class),r.getTimestamp("measured_at").toInstant(),r.getBigDecimal("measured_value"),r.getString("note"));}
    private void validateFields(String title,String type,String period,LocalDate start,LocalDate end,BigDecimal target,String unit){
        if(title==null||title.isBlank()||title.trim().length()>180)throw bad("Goal title is required (max 180 characters)");
        String t=normalize(type,TYPES,"goal type"),p=normalize(period,PERIODS,"period type");
        if(start==null||end==null||start.isAfter(end))throw bad("A valid goal period is required");
        if(target==null||target.signum()<=0)throw bad("Target value must be positive");
        String expected=switch(t){case "TIME"->"MINUTES";case "CONTENT"->"ITEMS";case "ACTIVITY"->"ACTIVITIES";default->"PERCENT";};
        if(unit==null||!unit.trim().equalsIgnoreCase(expected))throw bad("Unit for "+t+" goals must be "+expected);
        if(p.equals("DAILY")&&!start.equals(end))throw bad("Daily goals must start and end on the same date");
        if(p.equals("WEEKLY")&&java.time.temporal.ChronoUnit.DAYS.between(start,end)!=6)throw bad("Weekly goals must cover exactly seven calendar days");
        if(t.equals("PERFORMANCE")&&target.compareTo(BigDecimal.valueOf(100))>0)throw bad("Performance target cannot exceed 100 percent");
    }
    private void requireExists(String table,UUID owner,UUID id,boolean active){
        String sql="SELECT COUNT(*) FROM "+table+" WHERE owner_id=? AND id=?"+(active?" AND archived_at IS NULL":"");
        Integer n=jdbc.queryForObject(sql,Integer.class,owner,id);if(n==null||n==0)throw notFound("Related record not found");
    }
    private String normalize(String v,Set<String> allowed,String field){String s=v==null?"":v.trim().toUpperCase();if(!allowed.contains(s))throw bad("Unsupported "+field);return s;}
    private String clean(String s){return s==null||s.isBlank()?null:s.trim();}
    private ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
    private EntityNotFoundException notFound(String m){return new EntityNotFoundException(m);}
}
