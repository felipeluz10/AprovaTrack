package br.com.aprovatrack.professional.application;

import jakarta.persistence.EntityNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class ProfessionalProfileService {
    private static final Set<String> GOAL_STATUSES=Set.of("ACTIVE","PAUSED","COMPLETED");
    private static final Set<String> AVAILABILITY_TYPES=Set.of("FIXED","FLEXIBLE","HYBRID");
    private static final Set<String> PREFERENCES=Set.of("PREFERRED","POSSIBLE","PROHIBITED");
    private static final Set<String> EXCEPTION_TYPES=Set.of("UNAVAILABLE","ADDITIONAL");
    private final JdbcTemplate jdbc;
    public ProfessionalProfileService(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public record Goal(UUID id,String title,String area,String description,int priority,String status,LocalDate targetDate,boolean primary){}
    public record Settings(String availabilityType,int weeklyMaxMinutes,int dailyTargetMinutes,int dailyMaxMinutes,int bufferPercent){}
    public record Window(UUID id,int dayOfWeek,LocalTime startTime,LocalTime endTime,String preference){}
    public record ExceptionDay(UUID id,LocalDate date,String type,LocalTime startTime,LocalTime endTime,String note){}

    @Transactional(readOnly=true)
    public List<Goal> goals(UUID owner){return jdbc.query("""
      SELECT id,title,area,description,priority,status,target_date,is_primary FROM app.professional_goal
      WHERE owner_id=? AND archived_at IS NULL ORDER BY is_primary DESC,priority,title
      """,this::mapGoal,owner);}
    @Transactional
    public Goal createGoal(UUID owner,String title,String area,String description,Integer priority,String status,LocalDate targetDate,boolean primary){
        String t=required(title,180,"Goal title");int p=priority==null?3:priority;if(p<1||p>5)throw bad("Priority must be between 1 and 5");
        String s=normalize(status==null?"ACTIVE":status,GOAL_STATUSES,"goal status");
        if(primary&&s.equals("ACTIVE"))jdbc.update("UPDATE app.professional_goal SET is_primary=FALSE,updated_at=now() WHERE owner_id=? AND archived_at IS NULL",owner);
        UUID id=UUID.randomUUID();Timestamp now=Timestamp.from(Instant.now());
        jdbc.update("""
          INSERT INTO app.professional_goal(id,owner_id,title,area,description,priority,status,target_date,is_primary,created_at,updated_at)
          VALUES (?,?,?,?,?,?,?,?,?,?,?)
          """,id,owner,t,clean(area),clean(description),p,s,targetDate,primary&&s.equals("ACTIVE"),now,now);
        return getGoal(owner,id);
    }
    @Transactional(readOnly=true)
    public Goal getGoal(UUID owner,UUID id){return jdbc.query("""
      SELECT id,title,area,description,priority,status,target_date,is_primary FROM app.professional_goal
      WHERE owner_id=? AND id=? AND archived_at IS NULL
      """,this::mapGoal,owner,id).stream().findFirst().orElseThrow(()->notFound("Professional goal not found"));}
    @Transactional
    public Goal updateGoal(UUID owner,UUID id,String title,String area,String description,Integer priority,String status,LocalDate targetDate){
        getGoal(owner,id);int p=priority==null?3:priority;if(p<1||p>5)throw bad("Priority must be between 1 and 5");
        String s=normalize(status,GOAL_STATUSES,"goal status");
        if(!s.equals("ACTIVE"))jdbc.update("UPDATE app.professional_goal SET is_primary=FALSE WHERE owner_id=? AND id=?",owner,id);
        jdbc.update("UPDATE app.professional_goal SET title=?,area=?,description=?,priority=?,status=?,target_date=?,updated_at=now() WHERE owner_id=? AND id=?",
            required(title,180,"Goal title"),clean(area),clean(description),p,s,targetDate,owner,id);
        return getGoal(owner,id);
    }
    @Transactional
    public void setPrimaryGoal(UUID owner,UUID id){
        Goal goal=getGoal(owner,id);if(!goal.status().equals("ACTIVE"))throw bad("Only active goals can be primary");
        jdbc.update("UPDATE app.professional_goal SET is_primary=FALSE,updated_at=now() WHERE owner_id=? AND archived_at IS NULL",owner);
        jdbc.update("UPDATE app.professional_goal SET is_primary=TRUE,updated_at=now() WHERE owner_id=? AND id=?",owner,id);
    }
    @Transactional
    public void archiveGoal(UUID owner,UUID id){getGoal(owner,id);jdbc.update("UPDATE app.professional_goal SET archived_at=now(),is_primary=FALSE,updated_at=now() WHERE owner_id=? AND id=?",owner,id);}

    @Transactional(readOnly=true)
    public Settings settings(UUID owner){
        return jdbc.query("SELECT availability_type,weekly_max_minutes,daily_target_minutes,daily_max_minutes,buffer_percent FROM app.study_availability_setting WHERE owner_id=?",
            (r,n)->new Settings(r.getString(1),r.getInt(2),r.getInt(3),r.getInt(4),r.getInt(5)),owner)
            .stream().findFirst().orElse(new Settings("HYBRID",0,0,0,15));
    }
    @Transactional
    public Settings saveSettings(UUID owner,String type,Integer weekly,Integer target,Integer dailyMax,Integer buffer){
        String t=normalize(type,AVAILABILITY_TYPES,"availability type");
        int w=weekly==null?0:weekly,d=target==null?0:target,m=dailyMax==null?0:dailyMax,b=buffer==null?15:buffer;
        if(w<0||w>10080||d<0||d>1440||m<0||m>1440||d>m)throw bad("Availability limits are invalid");
        if(b<10||b>20)throw bad("Buffer must be between 10 and 20 percent");
        jdbc.update("""
          INSERT INTO app.study_availability_setting(owner_id,availability_type,weekly_max_minutes,daily_target_minutes,daily_max_minutes,buffer_percent,updated_at)
          VALUES (?,?,?,?,?,?,now())
          ON CONFLICT(owner_id) DO UPDATE SET availability_type=EXCLUDED.availability_type,weekly_max_minutes=EXCLUDED.weekly_max_minutes,
            daily_target_minutes=EXCLUDED.daily_target_minutes,daily_max_minutes=EXCLUDED.daily_max_minutes,
            buffer_percent=EXCLUDED.buffer_percent,updated_at=now()
          """,owner,t,w,d,m,b);
        return settings(owner);
    }
    @Transactional(readOnly=true)
    public List<Window> windows(UUID owner){return jdbc.query("""
      SELECT id,day_of_week,start_time,end_time,preference FROM app.availability_window
      WHERE owner_id=? ORDER BY day_of_week,start_time
      """,this::mapWindow,owner);}
    @Transactional
    public Window addWindow(UUID owner,int day,LocalTime start,LocalTime end,String preference){
        validateDay(day);validateRange(start,end);String p=normalize(preference,PREFERENCES,"window preference");
        Integer rest=jdbc.queryForObject("SELECT COUNT(*) FROM app.availability_rest_day WHERE owner_id=? AND day_of_week=?",Integer.class,owner,day);
        if(rest!=null&&rest>0)throw bad("A rest day cannot contain availability windows");
        Integer overlap=jdbc.queryForObject("""
          SELECT COUNT(*) FROM app.availability_window WHERE owner_id=? AND day_of_week=?
            AND start_time < ? AND end_time > ?
          """,Integer.class,owner,day,Time.valueOf(end),Time.valueOf(start));
        if(overlap!=null&&overlap>0)throw bad("Availability windows cannot overlap");
        UUID id=UUID.randomUUID();jdbc.update("""
          INSERT INTO app.availability_window(id,owner_id,day_of_week,start_time,end_time,preference,created_at)
          VALUES (?,?,?,?,?,?,now())
          """,id,owner,day,Time.valueOf(start),Time.valueOf(end),p);
        return jdbc.queryForObject("SELECT id,day_of_week,start_time,end_time,preference FROM app.availability_window WHERE owner_id=? AND id=?",this::mapWindow,owner,id);
    }
    @Transactional
    public void deleteWindow(UUID owner,UUID id){int n=jdbc.update("DELETE FROM app.availability_window WHERE owner_id=? AND id=?",owner,id);if(n==0)throw notFound("Availability window not found");}
    @Transactional(readOnly=true)
    public List<Integer> restDays(UUID owner){return jdbc.query("SELECT day_of_week FROM app.availability_rest_day WHERE owner_id=? ORDER BY day_of_week",(r,n)->r.getInt(1),owner);}
    @Transactional
    public void setRestDay(UUID owner,int day,boolean rest){
        validateDay(day);
        if(rest){
            Integer n=jdbc.queryForObject("SELECT COUNT(*) FROM app.availability_window WHERE owner_id=? AND day_of_week=?",Integer.class,owner,day);
            if(n!=null&&n>0)throw bad("Remove availability windows before marking this day as rest");
            jdbc.update("INSERT INTO app.availability_rest_day(owner_id,day_of_week,created_at) VALUES (?,?,now()) ON CONFLICT DO NOTHING",owner,day);
        }else jdbc.update("DELETE FROM app.availability_rest_day WHERE owner_id=? AND day_of_week=?",owner,day);
    }
    @Transactional(readOnly=true)
    public List<ExceptionDay> exceptions(UUID owner){return jdbc.query("""
      SELECT id,exception_date,exception_type,start_time,end_time,note FROM app.availability_exception
      WHERE owner_id=? ORDER BY exception_date,start_time
      """,this::mapException,owner);}
    @Transactional
    public ExceptionDay addException(UUID owner,LocalDate date,String type,LocalTime start,LocalTime end,String note){
        if(date==null)throw bad("Exception date is required");String t=normalize(type,EXCEPTION_TYPES,"exception type");
        if(t.equals("ADDITIONAL"))validateRange(start,end);
        if((start==null)!=(end==null))throw bad("Both exception times must be supplied together");
        Integer overlap=jdbc.queryForObject("""
          SELECT COUNT(*) FROM app.availability_exception WHERE owner_id=? AND exception_date=?
            AND ((start_time IS NULL AND end_time IS NULL) OR (CAST(? AS TIME) IS NULL AND CAST(? AS TIME) IS NULL)
              OR (start_time < CAST(? AS TIME) AND end_time > CAST(? AS TIME)))
          """,Integer.class,owner,date,start==null?null:Time.valueOf(start),end==null?null:Time.valueOf(end),
            start==null?null:Time.valueOf(end),start==null?null:Time.valueOf(start));
        if(overlap!=null&&overlap>0)throw bad("Availability exceptions cannot overlap");
        UUID id=UUID.randomUUID();
        jdbc.update("""
          INSERT INTO app.availability_exception(id,owner_id,exception_date,exception_type,start_time,end_time,note,created_at)
          VALUES (?,?,?,?,?,?,?,now())
          """,id,owner,date,t,start==null?null:Time.valueOf(start),end==null?null:Time.valueOf(end),clean(note));
        return jdbc.queryForObject("SELECT id,exception_date,exception_type,start_time,end_time,note FROM app.availability_exception WHERE owner_id=? AND id=?",this::mapException,owner,id);
    }
    @Transactional
    public void deleteException(UUID owner,UUID id){int n=jdbc.update("DELETE FROM app.availability_exception WHERE owner_id=? AND id=?",owner,id);if(n==0)throw notFound("Availability exception not found");}

    private Goal mapGoal(ResultSet r,int n)throws SQLException{return new Goal(r.getObject("id",UUID.class),r.getString("title"),r.getString("area"),r.getString("description"),r.getInt("priority"),r.getString("status"),r.getObject("target_date",LocalDate.class),r.getBoolean("is_primary"));}
    private Window mapWindow(ResultSet r,int n)throws SQLException{return new Window(r.getObject("id",UUID.class),r.getInt("day_of_week"),r.getTime("start_time").toLocalTime(),r.getTime("end_time").toLocalTime(),r.getString("preference"));}
    private ExceptionDay mapException(ResultSet r,int n)throws SQLException{return new ExceptionDay(r.getObject("id",UUID.class),r.getObject("exception_date",LocalDate.class),r.getString("exception_type"),r.getTime("start_time")==null?null:r.getTime("start_time").toLocalTime(),r.getTime("end_time")==null?null:r.getTime("end_time").toLocalTime(),r.getString("note"));}
    private void validateDay(int day){if(day<1||day>7)throw bad("Day of week must be between 1 (Monday) and 7 (Sunday)");}
    private void validateRange(LocalTime start,LocalTime end){if(start==null||end==null||!start.isBefore(end))throw bad("A valid start and end time are required");}
    private String normalize(String s,Set<String> allowed,String field){String v=s==null?"":s.trim().toUpperCase();if(!allowed.contains(v))throw bad("Unsupported "+field);return v;}
    private String required(String s,int max,String field){if(s==null||s.isBlank()||s.trim().length()>max)throw bad(field+" is required (max "+max+" characters)");return s.trim();}
    private String clean(String s){return s==null||s.isBlank()?null:s.trim();}
    private ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
    private EntityNotFoundException notFound(String m){return new EntityNotFoundException(m);}
}
