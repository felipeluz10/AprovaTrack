package br.com.aprovatrack.planning.application;

import jakarta.persistence.EntityNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.sql.*;
import java.time.*;
import java.util.*;

@Service
public class StudyActivityService {
    private final JdbcTemplate jdbc;
    public StudyActivityService(JdbcTemplate jdbc){this.jdbc=jdbc;}

    public record Activity(UUID id,UUID planId,UUID planItemId,UUID goalId,UUID contestId,UUID contentId,UUID reviewId,
        String title,String activityKind,LocalDate plannedDate,int plannedMinutes,String status,
        long activeSeconds,Instant createdAt,Instant completedAt){}
    public record Session(UUID id,UUID activityId,String status,Instant startedAt,Instant pausedAt,Instant endedAt,long activeSeconds){}
    public record StatusRequest(String status){}
    private static final long HEARTBEAT_TIMEOUT_SECONDS = 90;

    @Transactional
    public List<Activity> createFromApprovedPlan(UUID owner,UUID planId){
        String status=jdbc.query("SELECT status FROM app.study_plan WHERE owner_id=? AND id=?",
            rs->rs.next()?rs.getString(1):null,owner,planId);
        if(status==null)throw notFound("Study plan not found");
        if(!status.equals("APPROVED"))throw conflict("Only approved plans can create activities");
        // Reconcile a replan against the prior activities by their logical learning target.
        // Keep the activity id, status, sessions and learning evidence; only move its plan linkage
        // and scheduling fields to the newly approved item.
        jdbc.update("""
            WITH items AS (
              SELECT i.*,
                CASE WHEN i.review_id IS NOT NULL THEN 'R:'||i.review_id::text
                     WHEN i.content_id IS NOT NULL THEN 'C:'||i.content_id::text||':'||i.activity_kind
                     WHEN i.goal_id IS NOT NULL THEN 'G:'||i.goal_id::text||':'||i.activity_kind
                END AS match_key,
                row_number() OVER (
                  PARTITION BY CASE WHEN i.review_id IS NOT NULL THEN 'R:'||i.review_id::text
                                    WHEN i.content_id IS NOT NULL THEN 'C:'||i.content_id::text||':'||i.activity_kind
                                    WHEN i.goal_id IS NOT NULL THEN 'G:'||i.goal_id::text||':'||i.activity_kind END
                  ORDER BY i.sequence_order,i.id
                ) AS match_order
              FROM app.study_plan_item i
              JOIN app.study_plan p ON p.id=i.plan_id AND p.owner_id=i.owner_id
              WHERE i.owner_id=? AND i.plan_id=? AND p.generation_reason='REPLAN'
            ), activities AS (
              SELECT a.*,
                CASE WHEN a.review_id IS NOT NULL THEN 'R:'||a.review_id::text
                     WHEN a.content_id IS NOT NULL THEN 'C:'||a.content_id::text||':'||a.activity_kind
                     WHEN a.goal_id IS NOT NULL THEN 'G:'||a.goal_id::text||':'||a.activity_kind
                END AS match_key,
                row_number() OVER (
                  PARTITION BY CASE WHEN a.review_id IS NOT NULL THEN 'R:'||a.review_id::text
                                    WHEN a.content_id IS NOT NULL THEN 'C:'||a.content_id::text||':'||a.activity_kind
                                    WHEN a.goal_id IS NOT NULL THEN 'G:'||a.goal_id::text||':'||a.activity_kind END
                  ORDER BY CASE a.status WHEN 'COMPLETED' THEN 0 WHEN 'PARTIAL' THEN 1
                                         WHEN 'IN_PROGRESS' THEN 2 ELSE 3 END,
                           a.created_at,a.id
                ) AS match_order
              FROM app.study_activity a
              WHERE a.owner_id=? AND a.plan_id<>?
                AND a.status<>'CANCELED'
            ), matches AS (
              SELECT i.id AS item_id,a.id AS activity_id
              FROM items i
              JOIN activities a ON a.match_key=i.match_key AND a.match_order=i.match_order
              WHERE i.match_key IS NOT NULL
            )
            UPDATE app.study_activity a SET
              plan_item_id=i.id,plan_id=i.plan_id,goal_id=i.goal_id,contest_id=i.contest_id,
              content_id=i.content_id,review_id=i.review_id,
              title=COALESCE(i.content_title_snapshot,i.goal_title_snapshot,'Estudo'),
              activity_kind=i.activity_kind,planned_date=i.planned_date,
              planned_minutes=i.planned_minutes,updated_at=now()
            FROM matches m JOIN app.study_plan_item i ON i.id=m.item_id
            WHERE a.id=m.activity_id AND a.owner_id=i.owner_id
            """,owner,planId,owner,planId);
        jdbc.update("""
            INSERT INTO app.study_activity(id,owner_id,plan_item_id,plan_id,goal_id,contest_id,content_id,review_id,title,
              activity_kind,planned_date,planned_minutes,status)
            SELECT gen_random_uuid(),i.owner_id,i.id,i.plan_id,i.goal_id,i.contest_id,i.content_id,i.review_id,
              COALESCE(i.content_title_snapshot,i.goal_title_snapshot,'Estudo'),i.activity_kind,i.planned_date,
              i.planned_minutes,'PLANNED'
            FROM app.study_plan_item i
            WHERE i.owner_id=? AND i.plan_id=?
            ON CONFLICT(owner_id,plan_item_id) DO NOTHING
            """,owner,planId);
        return list(owner,planId,null);
    }

    @Transactional
    public List<Activity> list(UUID owner,UUID planId,String status){
        recoverStaleSessions(owner);
        return jdbc.query("""
            SELECT a.id,a.plan_id,a.plan_item_id,a.goal_id,a.contest_id,a.content_id,a.title,a.activity_kind,
              a.planned_date,a.planned_minutes,a.status,a.created_at,a.completed_at,a.review_id,
              COALESCE((SELECT SUM(EXTRACT(EPOCH FROM (COALESCE(sg.ended_at,ss.last_heartbeat_at,sg.started_at)-sg.started_at))::bigint)
                FROM app.study_session ss JOIN app.study_session_segment sg ON sg.session_id=ss.id AND sg.owner_id=ss.owner_id
                WHERE ss.owner_id=a.owner_id AND ss.activity_id=a.id),0) active_seconds
            FROM app.study_activity a WHERE a.owner_id=? AND (CAST(? AS UUID) IS NULL OR a.plan_id=CAST(? AS UUID))
              AND (CAST(? AS VARCHAR) IS NULL OR a.status=CAST(? AS VARCHAR)) ORDER BY a.planned_date,a.created_at
            """,(rs,n)->mapActivity(rs),owner,planId,planId,status,status);
    }
    @Transactional
    public Activity get(UUID owner,UUID id){
        return list(owner,null,null).stream().filter(a->a.id().equals(id)).findFirst().orElseThrow(()->notFound("Activity not found"));
    }
    @Transactional
    public Activity changeStatus(UUID owner,UUID id,String next){
        Set<String> allowed=Set.of("PENDING","PLANNED","PARTIAL","POSTPONED","CANCELED","COMPLETED");
        if(!allowed.contains(next))throw bad("Invalid activity status");
        Activity a=get(owner,id);
        if(a.status().equals("COMPLETED")||a.status().equals("CANCELED"))throw conflict("Reopen completed or canceled activities through an explicit future workflow");
        if(jdbc.queryForObject("SELECT COUNT(*) FROM app.study_session WHERE owner_id=? AND activity_id=? AND status<>'COMPLETED'",Integer.class,owner,id)>0)
            throw conflict("Finish or pause the active session before changing activity status");
        jdbc.update("UPDATE app.study_activity SET status=?,completed_at=CASE WHEN ?='COMPLETED' THEN now() ELSE NULL END,updated_at=now() WHERE owner_id=? AND id=?",next,next,owner,id);
        return get(owner,id);
    }
    @Transactional
    public Session start(UUID owner,UUID activityId){
        recoverStaleSessions(owner);
        Activity a=get(owner,activityId);
        if(a.status().equals("COMPLETED")||a.status().equals("CANCELED"))throw conflict("Activity is not available for study");
        if(jdbc.queryForObject("SELECT COUNT(*) FROM app.study_session WHERE owner_id=? AND status='RUNNING'",Integer.class,owner)>0)
            throw conflict("Another study session is already running");
        UUID id=UUID.randomUUID();Timestamp now=Timestamp.from(Instant.now());
        jdbc.update("INSERT INTO app.study_session(id,owner_id,activity_id,status,started_at,last_heartbeat_at) VALUES(?,?,?,'RUNNING',?,?)",id,owner,activityId,now,now);
        jdbc.update("INSERT INTO app.study_session_segment(id,owner_id,session_id,started_at) VALUES(?,?,?,?)",UUID.randomUUID(),owner,id,now);
        jdbc.update("UPDATE app.study_activity SET status='IN_PROGRESS',updated_at=now() WHERE owner_id=? AND id=?",owner,activityId);
        return getSession(owner,id);
    }
    @Transactional
    public Session pause(UUID owner,UUID id){
        Session s=getSession(owner,id);if(!s.status().equals("RUNNING"))throw conflict("Only running sessions can be paused");
        Timestamp now=Timestamp.from(Instant.now());
        jdbc.update("UPDATE app.study_session_segment SET ended_at=? WHERE owner_id=? AND session_id=? AND ended_at IS NULL",now,owner,id);
        jdbc.update("UPDATE app.study_session SET status='PAUSED',paused_at=? WHERE owner_id=? AND id=?",now,owner,id);
        return getSession(owner,id);
    }
    @Transactional
    public Session resume(UUID owner,UUID id){
        recoverStaleSessions(owner);
        Session s=getSession(owner,id);if(!s.status().equals("PAUSED"))throw conflict("Only paused sessions can be resumed");
        if(jdbc.queryForObject("SELECT COUNT(*) FROM app.study_session WHERE owner_id=? AND status='RUNNING'",Integer.class,owner)>0)
            throw conflict("Another study session is already running");
        Timestamp now=Timestamp.from(Instant.now());
        jdbc.update("UPDATE app.study_session SET status='RUNNING',paused_at=NULL,last_heartbeat_at=? WHERE owner_id=? AND id=?",now,owner,id);
        jdbc.update("INSERT INTO app.study_session_segment(id,owner_id,session_id,started_at) VALUES(?,?,?,?)",UUID.randomUUID(),owner,id,now);
        return getSession(owner,id);
    }
    @Transactional
    public Session finish(UUID owner,UUID id){
        Session s=getSession(owner,id);if(s.status().equals("COMPLETED"))throw conflict("Session is already completed");
        Timestamp now=Timestamp.from(Instant.now());
        if(s.status().equals("RUNNING"))jdbc.update("UPDATE app.study_session_segment SET ended_at=? WHERE owner_id=? AND session_id=? AND ended_at IS NULL",now,owner,id);
        jdbc.update("UPDATE app.study_session SET status='COMPLETED',ended_at=?,paused_at=NULL WHERE owner_id=? AND id=?",now,owner,id);
        return getSession(owner,id);
    }
    @Transactional
    public Session getSession(UUID owner,UUID id){
        recoverStaleSessions(owner);
        return jdbc.query("""
            SELECT s.id,s.activity_id,s.status,s.started_at,s.paused_at,s.ended_at,
              COALESCE((SELECT SUM(EXTRACT(EPOCH FROM (COALESCE(g.ended_at,s.last_heartbeat_at,g.started_at)-g.started_at))::bigint)
                FROM app.study_session_segment g WHERE g.owner_id=s.owner_id AND g.session_id=s.id),0) active_seconds
            FROM app.study_session s WHERE s.owner_id=? AND s.id=?
            """,rs->{if(!rs.next())throw notFound("Session not found");return new Session(rs.getObject(1,UUID.class),
                rs.getObject(2,UUID.class),rs.getString(3),rs.getTimestamp(4).toInstant(),
                rs.getTimestamp(5)==null?null:rs.getTimestamp(5).toInstant(),rs.getTimestamp(6)==null?null:rs.getTimestamp(6).toInstant(),rs.getLong(7));},owner,id);
    }
    @Transactional
    public Session getCurrentSession(UUID owner,UUID activityId){
        recoverStaleSessions(owner);
        get(owner,activityId);
        UUID sessionId=jdbc.query("""
            SELECT id FROM app.study_session
            WHERE owner_id=? AND activity_id=? AND status IN ('RUNNING','PAUSED')
            ORDER BY started_at DESC LIMIT 1
            """,rs->rs.next()?rs.getObject(1,UUID.class):null,owner,activityId);
        return sessionId==null?null:getSession(owner,sessionId);
    }
    @Transactional
    public Session heartbeat(UUID owner,UUID id){
        recoverStaleSessions(owner);
        Session session=getSession(owner,id);
        if(!session.status().equals("RUNNING"))throw conflict("Only running sessions accept heartbeats");
        Timestamp now=Timestamp.from(Instant.now());
        jdbc.update("UPDATE app.study_session SET last_heartbeat_at=? WHERE owner_id=? AND id=? AND status='RUNNING'",now,owner,id);
        return getSession(owner,id);
    }

    private void recoverStaleSessions(UUID owner){
        // Transition stale sessions and close their open segments atomically.
        // The RETURNING set contains only rows this statement actually recovered,
        // so a concurrent heartbeat or a manually paused session cannot have its
        // segment closed by a second, broader PAUSED-session update.
        jdbc.update("""
            WITH recovered AS (
                UPDATE app.study_session
                SET status='PAUSED', paused_at=last_heartbeat_at
                WHERE owner_id=? AND status='RUNNING'
                  AND last_heartbeat_at < now() - (? * interval '1 second')
                RETURNING owner_id,id,last_heartbeat_at
            )
            UPDATE app.study_session_segment g
            SET ended_at=recovered.last_heartbeat_at
            FROM recovered
            WHERE g.owner_id=recovered.owner_id
              AND g.session_id=recovered.id
              AND g.ended_at IS NULL
            """,owner,HEARTBEAT_TIMEOUT_SECONDS);
    }

    private Activity mapActivity(ResultSet r)throws SQLException{return new Activity(r.getObject("id",UUID.class),r.getObject("plan_id",UUID.class),
        r.getObject("plan_item_id",UUID.class),r.getObject("goal_id",UUID.class),r.getObject("contest_id",UUID.class),
        r.getObject("content_id",UUID.class),r.getObject("review_id",UUID.class),r.getString("title"),r.getString("activity_kind"),r.getDate("planned_date").toLocalDate(),
        r.getInt("planned_minutes"),r.getString("status"),r.getLong("active_seconds"),r.getTimestamp("created_at").toInstant(),
        r.getTimestamp("completed_at")==null?null:r.getTimestamp("completed_at").toInstant());}
    private ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
    private ResponseStatusException conflict(String m){return new ResponseStatusException(HttpStatus.CONFLICT,m);}
    private EntityNotFoundException notFound(String m){return new EntityNotFoundException(m);}
}
