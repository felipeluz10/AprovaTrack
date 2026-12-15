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
public class StudyReviewService {
    private final JdbcTemplate jdbc;
    public StudyReviewService(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public record Review(UUID id,UUID contentId,UUID sourceActivityId,LocalDate dueDate,String status,String modality,
        int intervalDays,String rationale,Instant completedAt,Instant createdAt){}
    public record Attempt(UUID id,UUID reviewId,int performance,int difficulty,int confidence,int questionCount,
        int correctCount,int durationMinutes,String notes,Instant attemptedAt){}
    public record CreateRequest(UUID contentId,UUID sourceActivityId,LocalDate dueDate,String modality){}
    public record CompleteRequest(int performance,int difficulty,int confidence,int questionCount,int correctCount,
        int durationMinutes,String notes){}
    public record PostponeRequest(LocalDate dueDate){}

    @Transactional
    public Review create(UUID owner,CreateRequest request){
        validateContent(owner,request.contentId());
        if(request.sourceActivityId()!=null)validateActivity(owner,request.sourceActivityId());
        if(request.dueDate()==null||request.dueDate().isBefore(LocalDate.now()))throw bad("dueDate must be today or later");
        String modality=normalizeModality(request.modality());
        UUID id=UUID.randomUUID();
        return jdbc.query("""
            INSERT INTO app.study_review(id,owner_id,content_id,source_activity_id,due_date,status,modality,interval_days,rationale)
            VALUES(?,?,?,?,?,'PENDING',?,1,'Revisão inicial agendada manualmente')
            RETURNING id,content_id,source_activity_id,due_date,status,modality,interval_days,rationale,completed_at,created_at
            """,rs->{rs.next();return map(rs);},id,owner,request.contentId(),request.sourceActivityId(),request.dueDate(),modality);
    }
    @Transactional(readOnly=true)
    public List<Review> list(UUID owner,LocalDate from,LocalDate to,String status){
        if(from!=null&&to!=null&&to.isBefore(from))throw bad("to must be on or after from");
        return jdbc.query("""
            SELECT id,content_id,source_activity_id,due_date,status,modality,interval_days,rationale,completed_at,created_at
            FROM app.study_review WHERE owner_id=? AND (CAST(? AS DATE) IS NULL OR due_date>=CAST(? AS DATE))
              AND (CAST(? AS DATE) IS NULL OR due_date<=CAST(? AS DATE))
              AND (CAST(? AS VARCHAR) IS NULL OR status=CAST(? AS VARCHAR))
            ORDER BY due_date,created_at
            """,(rs,n)->map(rs),owner,from,from,to,to,status,status);
    }
    @Transactional(readOnly=true)
    public List<Attempt> attempts(UUID owner,UUID reviewId){
        get(owner,reviewId);
        return jdbc.query("""
            SELECT id,review_id,performance,difficulty,confidence,question_count,correct_count,duration_minutes,notes,attempted_at
            FROM app.study_review_attempt WHERE owner_id=? AND review_id=? ORDER BY attempted_at,id
            """,(rs,n)->mapAttempt(rs),owner,reviewId);
    }
    @Transactional
    public Review complete(UUID owner,UUID id,CompleteRequest request){
        Review review=get(owner,id);
        if(!Set.of("PENDING","POSTPONED").contains(review.status()))throw conflict("Only pending reviews can be completed");
        validateScale(request.performance());validateScale(request.difficulty());validateScale(request.confidence());
        if(request.questionCount()<0||request.correctCount()<0||request.correctCount()>request.questionCount()||request.durationMinutes()<0)
            throw bad("Invalid question counts or duration");
        UUID attemptId=UUID.randomUUID();
        jdbc.update("""
            INSERT INTO app.study_review_attempt(id,owner_id,review_id,performance,difficulty,confidence,question_count,correct_count,duration_minutes,notes)
            VALUES(?,?,?,?,?,?,?,?,?,?)
            """,attemptId,owner,id,request.performance(),request.difficulty(),request.confidence(),request.questionCount(),
            request.correctCount(),request.durationMinutes(),request.notes());
        Timestamp now=Timestamp.from(Instant.now());
        jdbc.update("UPDATE app.study_review SET status='COMPLETED',completed_at=? WHERE owner_id=? AND id=?",now,owner,id);
        int nextInterval=switch(request.performance()){
            case 1,2->1;case 3->Math.min(45,Math.max(2,review.intervalDays()));case 4->Math.min(45,review.intervalDays()*2);
            default->Math.min(45,review.intervalDays()*3);
        };
        LocalDate nextDate=LocalDate.now().plusDays(nextInterval);
        String reason="Desempenho "+request.performance()+"/5; intervalo sugerido de "+nextInterval+" dia(s). Ajustável pelo usuário.";
        jdbc.update("""
            INSERT INTO app.study_review(id,owner_id,content_id,source_activity_id,due_date,status,modality,interval_days,rationale)
            VALUES(?,?,?,?,?,'PENDING',?,?,?)
            """,UUID.randomUUID(),owner,review.contentId(),review.sourceActivityId(),nextDate,review.modality(),nextInterval,reason);
        return get(owner,id);
    }
    @Transactional
    public Review postpone(UUID owner,UUID id,LocalDate dueDate){
        Review review=get(owner,id);
        if(!Set.of("PENDING","POSTPONED").contains(review.status()))throw conflict("Only pending reviews can be postponed");
        if(dueDate==null||dueDate.isBefore(LocalDate.now()))throw bad("dueDate must be today or later");
        jdbc.update("UPDATE app.study_review SET due_date=?,status='POSTPONED' WHERE owner_id=? AND id=?",dueDate,owner,id);
        return get(owner,id);
    }
    @Transactional
    public Review cancel(UUID owner,UUID id){
        Review review=get(owner,id);
        if(!Set.of("PENDING","POSTPONED").contains(review.status()))throw conflict("Only pending reviews can be canceled");
        jdbc.update("UPDATE app.study_review SET status='CANCELED' WHERE owner_id=? AND id=?",owner,id);
        return get(owner,id);
    }
    @Transactional(readOnly=true)
    public Review get(UUID owner,UUID id){
        return jdbc.query("""
            SELECT id,content_id,source_activity_id,due_date,status,modality,interval_days,rationale,completed_at,created_at
            FROM app.study_review WHERE owner_id=? AND id=?
            """,rs->{if(!rs.next())throw new EntityNotFoundException("Review not found");return map(rs);},owner,id);
    }
    private Review map(ResultSet rs)throws SQLException{return new Review(rs.getObject("id",UUID.class),rs.getObject("content_id",UUID.class),
        rs.getObject("source_activity_id",UUID.class),rs.getDate("due_date").toLocalDate(),rs.getString("status"),
        rs.getString("modality"),rs.getInt("interval_days"),rs.getString("rationale"),
        rs.getTimestamp("completed_at")==null?null:rs.getTimestamp("completed_at").toInstant(),rs.getTimestamp("created_at").toInstant());}
    private Attempt mapAttempt(ResultSet rs)throws SQLException{return new Attempt(rs.getObject("id",UUID.class),rs.getObject("review_id",UUID.class),
        rs.getInt("performance"),rs.getInt("difficulty"),rs.getInt("confidence"),rs.getInt("question_count"),rs.getInt("correct_count"),
        rs.getInt("duration_minutes"),rs.getString("notes"),rs.getTimestamp("attempted_at").toInstant());}
    private void validateContent(UUID owner,UUID id){if(id==null||jdbc.queryForObject("SELECT COUNT(*) FROM app.learning_content WHERE owner_id=? AND id=? AND archived_at IS NULL",Integer.class,owner,id)==0)throw new EntityNotFoundException("Content not found");}
    private void validateActivity(UUID owner,UUID id){if(jdbc.queryForObject("SELECT COUNT(*) FROM app.study_activity WHERE owner_id=? AND id=? AND status<>'CANCELED'",Integer.class,owner,id)==0)throw new EntityNotFoundException("Activity not found");}
    private String normalizeModality(String modality){String value=modality==null?"ACTIVE_RECALL":modality.toUpperCase(Locale.ROOT);if(!Set.of("REREADING","ACTIVE_RECALL","QUESTIONS","FLASHCARDS").contains(value))throw bad("Invalid review modality");return value;}
    private void validateScale(int value){if(value<1||value>5)throw bad("Values must be between 1 and 5");}
    private ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
    private ResponseStatusException conflict(String m){return new ResponseStatusException(HttpStatus.CONFLICT,m);}
}
