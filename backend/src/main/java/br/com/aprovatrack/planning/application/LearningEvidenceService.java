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
public class LearningEvidenceService {
    private final JdbcTemplate jdbc;
    public LearningEvidenceService(JdbcTemplate jdbc){this.jdbc=jdbc;}

    public record QuestionResult(UUID id,UUID activityId,UUID contentId,int questionCount,int correctCount,
        int incorrectCount,String source,Instant recordedAt){}
    public record SelfAssessment(UUID id,UUID activityId,UUID contentId,int difficulty,int perceivedPerformance,
        int confidence,String notes,Instant assessedAt){}
    public record Evidence(UUID activityId,List<QuestionResult> questionResults,List<SelfAssessment> assessments,
        int questionCount,int correctCount,int incorrectCount,Double accuracy){}
    public record Performance(UUID contentId,String contentName,int questionCount,int correctCount,int incorrectCount,
        Double accuracy,long assessmentCount,Double averageDifficulty,Double averagePerceivedPerformance,Double averageConfidence){}
    public record QuestionRequest(int questionCount,int correctCount,int incorrectCount,String source){}
    public record AssessmentRequest(int difficulty,int perceivedPerformance,int confidence,String notes){}

    @Transactional
    public QuestionResult recordQuestions(UUID owner,UUID activityId,QuestionRequest request){
        validateActivity(owner,activityId);
        if(request.questionCount()<=0||request.correctCount()<0||request.incorrectCount()<0
            ||request.questionCount()!=request.correctCount()+request.incorrectCount())
            throw bad("questionCount must be positive and equal correctCount + incorrectCount");
        UUID contentId=contentId(owner,activityId);
        UUID id=UUID.randomUUID();
        return jdbc.query("""
            INSERT INTO app.activity_question_result(id,owner_id,activity_id,content_id,question_count,correct_count,incorrect_count,source)
            VALUES(?,?,?,?,?,?,?,?) RETURNING id,activity_id,content_id,question_count,correct_count,incorrect_count,source,recorded_at
            """,rs->{rs.next();return mapQuestion(rs);},id,owner,activityId,contentId,request.questionCount(),
            request.correctCount(),request.incorrectCount(),request.source());
    }
    @Transactional
    public SelfAssessment recordAssessment(UUID owner,UUID activityId,AssessmentRequest request){
        validateActivity(owner,activityId);
        validateScale(request.difficulty());validateScale(request.perceivedPerformance());validateScale(request.confidence());
        UUID contentId=contentId(owner,activityId);
        return jdbc.query("""
            INSERT INTO app.activity_self_assessment(id,owner_id,activity_id,content_id,difficulty,perceived_performance,confidence,notes)
            VALUES(?,?,?,?,?,?,?,?) RETURNING id,activity_id,content_id,difficulty,perceived_performance,confidence,notes,assessed_at
            """,rs->{rs.next();return mapAssessment(rs);},UUID.randomUUID(),owner,activityId,contentId,
            request.difficulty(),request.perceivedPerformance(),request.confidence(),request.notes());
    }
    @Transactional(readOnly=true)
    public Evidence getActivityEvidence(UUID owner,UUID activityId){
        validateActivity(owner,activityId);
        List<QuestionResult> questions=jdbc.query("""
            SELECT id,activity_id,content_id,question_count,correct_count,incorrect_count,source,recorded_at
            FROM app.activity_question_result WHERE owner_id=? AND activity_id=? ORDER BY recorded_at,id
            """,(rs,n)->mapQuestion(rs),owner,activityId);
        List<SelfAssessment> assessments=jdbc.query("""
            SELECT id,activity_id,content_id,difficulty,perceived_performance,confidence,notes,assessed_at
            FROM app.activity_self_assessment WHERE owner_id=? AND activity_id=? ORDER BY assessed_at,id
            """,(rs,n)->mapAssessment(rs),owner,activityId);
        int total=questions.stream().mapToInt(QuestionResult::questionCount).sum();
        int correct=questions.stream().mapToInt(QuestionResult::correctCount).sum();
        int incorrect=questions.stream().mapToInt(QuestionResult::incorrectCount).sum();
        return new Evidence(activityId,questions,assessments,total,correct,incorrect,total==0?null:correct*100.0/total);
    }
    @Transactional(readOnly=true)
    public List<Performance> performance(UUID owner,UUID contentId,LocalDate from,LocalDate to){
        if(from!=null&&to!=null&&to.isBefore(from))throw bad("to must be on or after from");
        if(contentId!=null&&jdbc.queryForObject("SELECT COUNT(*) FROM app.learning_content WHERE owner_id=? AND id=?",Integer.class,owner,contentId)==0)
            throw new EntityNotFoundException("Content not found");
        return jdbc.query("""
            SELECT c.id,c.name,COALESCE(q.questions,0) questions,COALESCE(q.correct,0) correct,
              COALESCE(q.incorrect,0) incorrect,CASE WHEN COALESCE(q.questions,0)=0 THEN NULL
                ELSE q.correct*100.0/q.questions END accuracy,
              COALESCE(a.assessments,0) assessments,a.difficulty,a.performance,a.confidence
            FROM app.learning_content c
            LEFT JOIN LATERAL (
              SELECT SUM(question_count) questions,SUM(correct_count) correct,SUM(incorrect_count) incorrect
              FROM app.activity_question_result x WHERE x.owner_id=c.owner_id AND x.content_id=c.id
                AND (CAST(? AS DATE) IS NULL OR x.recorded_at>=CAST(? AS DATE))
                AND (CAST(? AS DATE) IS NULL OR x.recorded_at<(CAST(? AS DATE)+INTERVAL '1 day'))
            ) q ON TRUE
            LEFT JOIN LATERAL (
              SELECT COUNT(*) assessments,AVG(difficulty) difficulty,AVG(perceived_performance) performance,AVG(confidence) confidence
              FROM app.activity_self_assessment x WHERE x.owner_id=c.owner_id AND x.content_id=c.id
                AND (CAST(? AS DATE) IS NULL OR x.assessed_at>=CAST(? AS DATE))
                AND (CAST(? AS DATE) IS NULL OR x.assessed_at<(CAST(? AS DATE)+INTERVAL '1 day'))
            ) a ON TRUE
            WHERE c.owner_id=? AND c.archived_at IS NULL AND (CAST(? AS UUID) IS NULL OR c.id=CAST(? AS UUID))
            ORDER BY c.name
            """,(rs,n)->new Performance(rs.getObject("id",UUID.class),rs.getString("name"),rs.getInt("questions"),
                rs.getInt("correct"),rs.getInt("incorrect"),number(rs.getObject("accuracy")),rs.getLong("assessments"),
                number(rs.getObject("difficulty")),number(rs.getObject("performance")),number(rs.getObject("confidence"))),
            from,from,to,to,from,from,to,to,owner,contentId,contentId);
    }
    private void validateActivity(UUID owner,UUID id){
        Integer count=jdbc.queryForObject("SELECT COUNT(*) FROM app.study_activity WHERE owner_id=? AND id=? AND status<>'CANCELED'",Integer.class,owner,id);
        if(count==null||count==0)throw new EntityNotFoundException("Activity not found");
    }
    private UUID contentId(UUID owner,UUID activity){
        UUID id=jdbc.query("SELECT content_id FROM app.study_activity WHERE owner_id=? AND id=?",
            rs->rs.next()?rs.getObject(1,UUID.class):null,owner,activity);
        if(id==null)throw bad("Activity has no linked content; learning evidence requires a content association");
        return id;
    }
    private Double number(Object value){return value==null?null:((Number)value).doubleValue();}
    private void validateScale(int value){if(value<1||value>5)throw bad("Self-assessment values must be between 1 and 5");}
    private QuestionResult mapQuestion(ResultSet rs)throws SQLException{return new QuestionResult(rs.getObject("id",UUID.class),
        rs.getObject("activity_id",UUID.class),rs.getObject("content_id",UUID.class),rs.getInt("question_count"),
        rs.getInt("correct_count"),rs.getInt("incorrect_count"),rs.getString("source"),rs.getTimestamp("recorded_at").toInstant());}
    private SelfAssessment mapAssessment(ResultSet rs)throws SQLException{return new SelfAssessment(rs.getObject("id",UUID.class),
        rs.getObject("activity_id",UUID.class),rs.getObject("content_id",UUID.class),rs.getInt("difficulty"),
        rs.getInt("perceived_performance"),rs.getInt("confidence"),rs.getString("notes"),rs.getTimestamp("assessed_at").toInstant());}
    private ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
}
