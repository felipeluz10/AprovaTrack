package br.com.aprovatrack.planning.application;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.*;

@Service
public class DashboardService {
    private final JdbcTemplate jdbc;
    public DashboardService(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public record Overview(LocalDate from,LocalDate to,int plannedMinutes,long activeSeconds,
        int activityCount,int completedActivities,int partialActivities,int pendingActivities,
        int questionCount,int correctCount,int incorrectCount,Double accuracy,
        int overdueReviews,int upcomingReviews,Instant generatedAt){}

    @Transactional(readOnly=true)
    public Overview overview(UUID owner,LocalDate from,LocalDate to,UUID contestId){
        if(from==null||to==null)throw bad("from and to are required");
        if(to.isBefore(from))throw bad("to must be on or after from");
        if(contestId!=null&&jdbc.queryForObject("SELECT COUNT(*) FROM app.contest WHERE owner_id=? AND id=?",Integer.class,owner,contestId)==0)
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,"Contest not found");
        int planned=jdbc.queryForObject("""
            SELECT COALESCE(SUM(planned_minutes),0) FROM app.study_activity
            WHERE owner_id=? AND planned_date BETWEEN ? AND ? AND (CAST(? AS UUID) IS NULL OR contest_id=CAST(? AS UUID))
            """,Integer.class,owner,from,to,contestId,contestId);
        long active=jdbc.queryForObject("""
            SELECT COALESCE(SUM(GREATEST(0,EXTRACT(EPOCH FROM
              (LEAST(COALESCE(g.ended_at,now()),(?::date+INTERVAL '1 day'))-
               GREATEST(g.started_at,?::date))))::bigint),0)
            FROM app.study_session_segment g
            JOIN app.study_session s ON s.id=g.session_id AND s.owner_id=g.owner_id
            JOIN app.study_activity a ON a.id=s.activity_id AND a.owner_id=s.owner_id
            WHERE g.owner_id=? AND g.started_at<(?::date+INTERVAL '1 day')
              AND COALESCE(g.ended_at,now())>=?::date
              AND (CAST(? AS UUID) IS NULL OR a.contest_id=CAST(? AS UUID))
            """,Long.class,to,from,owner,to,from,contestId,contestId);
        int[] counts=jdbc.query("""
            SELECT COUNT(*) total,COUNT(*) FILTER(WHERE status='COMPLETED') completed,
              COUNT(*) FILTER(WHERE status='PARTIAL') partial,
              COUNT(*) FILTER(WHERE status IN ('PENDING','PLANNED','IN_PROGRESS','POSTPONED')) pending
            FROM app.study_activity WHERE owner_id=? AND planned_date BETWEEN ? AND ?
              AND (CAST(? AS UUID) IS NULL OR contest_id=CAST(? AS UUID))
            """,rs->{rs.next();return new int[]{rs.getInt(1),rs.getInt(2),rs.getInt(3),rs.getInt(4)};},owner,from,to,contestId,contestId);
        int[] questions=jdbc.query("""
            SELECT COALESCE(SUM(q.question_count),0),COALESCE(SUM(q.correct_count),0),COALESCE(SUM(q.incorrect_count),0)
            FROM app.activity_question_result q
            JOIN app.study_activity a ON a.id=q.activity_id AND a.owner_id=q.owner_id
            WHERE q.owner_id=? AND q.recorded_at>=?::date AND q.recorded_at<(?::date+INTERVAL '1 day')
              AND (CAST(? AS UUID) IS NULL OR a.contest_id=CAST(? AS UUID))
            """,rs->{rs.next();return new int[]{rs.getInt(1),rs.getInt(2),rs.getInt(3)};},owner,from,to,contestId,contestId);
        int overdue=jdbc.queryForObject("""
            SELECT COUNT(*) FROM app.study_review WHERE owner_id=? AND status IN ('PENDING','POSTPONED') AND due_date<CURRENT_DATE
            """,Integer.class,owner);
        int upcoming=jdbc.queryForObject("""
            SELECT COUNT(*) FROM app.study_review WHERE owner_id=? AND status IN ('PENDING','POSTPONED')
              AND due_date BETWEEN CURRENT_DATE AND CURRENT_DATE+7
            """,Integer.class,owner);
        Double accuracy=questions[0]==0?null:questions[1]*100.0/questions[0];
        return new Overview(from,to,planned,active,counts[0],counts[1],counts[2],counts[3],
            questions[0],questions[1],questions[2],accuracy,overdue,upcoming,Instant.now());
    }
    private ResponseStatusException bad(String message){return new ResponseStatusException(HttpStatus.BAD_REQUEST,message);}
}
