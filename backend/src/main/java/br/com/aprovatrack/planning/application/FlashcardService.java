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
public class FlashcardService {
    private final JdbcTemplate jdbc;
    public FlashcardService(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public record Deck(UUID id,String name,String description,Instant createdAt){}
    public record Card(UUID id,String cardType,String front,String back,String explanation,String optionsJson,LocalDate nextReviewDate){}
    public record Attempt(UUID id,UUID flashcardId,String rating,int confidence,int durationSeconds,LocalDate nextReviewDate,Instant attemptedAt){}
    public record CreateDeck(String name,String description){}
    public record CreateCard(String cardType,String front,String back,String explanation,String optionsJson){}
    public record UpdateCard(String front,String back,String explanation,String optionsJson){}
    public record AttemptRequest(String responseText,String rating,int confidence,int durationSeconds){}

    @Transactional
    public Deck createDeck(UUID owner,CreateDeck req){
        if(req.name()==null||req.name().isBlank()||req.name().length()>160)throw bad("Deck name is required (max 160 characters)");
        return jdbc.query("INSERT INTO app.flashcard_deck(id,owner_id,name,description) VALUES(?,?,?,?) RETURNING id,name,description,created_at",
            rs->{rs.next();return new Deck(rs.getObject(1,UUID.class),rs.getString(2),rs.getString(3),rs.getTimestamp(4).toInstant());},
            UUID.randomUUID(),owner,req.name().trim(),req.description());
    }
    @Transactional(readOnly=true)
    public List<Deck> decks(UUID owner){
        return jdbc.query("SELECT id,name,description,created_at FROM app.flashcard_deck WHERE owner_id=? AND archived_at IS NULL ORDER BY name",
            (rs,n)->new Deck(rs.getObject(1,UUID.class),rs.getString(2),rs.getString(3),rs.getTimestamp(4).toInstant()),owner);
    }
    @Transactional
    public Card createCard(UUID owner,CreateCard req){
        String type=normalizeType(req.cardType());
        if(req.front()==null||req.front().isBlank()||req.back()==null||req.back().isBlank())throw bad("Front and back are required");
        return jdbc.query("""
            INSERT INTO app.flashcard(id,owner_id,card_type,front,back,explanation,options_json)
            VALUES(?,?,?,?,?,?,?) RETURNING id,card_type,front,back,explanation,options_json,next_review_date
            """,rs->{rs.next();return mapCard(rs);},UUID.randomUUID(),owner,type,req.front(),req.back(),req.explanation(),req.optionsJson());
    }
    @Transactional(readOnly=true)
    public List<Card> cards(UUID owner,UUID deckId,UUID contentId,boolean dueOnly){
        return jdbc.query("""
            SELECT DISTINCT c.id,c.card_type,c.front,c.back,c.explanation,c.options_json,c.next_review_date,c.created_at
            FROM app.flashcard c
            LEFT JOIN app.flashcard_deck_card dc ON dc.flashcard_id=c.id AND dc.owner_id=c.owner_id
            LEFT JOIN app.flashcard_content fc ON fc.flashcard_id=c.id AND fc.owner_id=c.owner_id
            WHERE c.owner_id=? AND c.archived_at IS NULL
              AND (CAST(? AS UUID) IS NULL OR dc.deck_id=CAST(? AS UUID))
              AND (CAST(? AS UUID) IS NULL OR fc.content_id=CAST(? AS UUID))
              AND (NOT ? OR c.next_review_date IS NULL OR c.next_review_date<=CURRENT_DATE)
            ORDER BY c.next_review_date NULLS FIRST,c.created_at
            """,(rs,n)->mapCard(rs),owner,deckId,deckId,contentId,contentId,dueOnly);
    }
    @Transactional
    public Card updateCard(UUID owner,UUID id,UpdateCard req){
        if(req.front()==null||req.front().isBlank()||req.back()==null||req.back().isBlank())throw bad("Front and back are required");
        int n=jdbc.update("UPDATE app.flashcard SET front=?,back=?,explanation=?,options_json=?,updated_at=now() WHERE owner_id=? AND id=? AND archived_at IS NULL",
            req.front(),req.back(),req.explanation(),req.optionsJson(),owner,id);
        if(n==0)throw new EntityNotFoundException("Flashcard not found");
        return getCard(owner,id);
    }
    @Transactional
    public void associateDeck(UUID owner,UUID cardId,UUID deckId){
        ensureCard(owner,cardId);ensureDeck(owner,deckId);
        jdbc.update("INSERT INTO app.flashcard_deck_card(owner_id,deck_id,flashcard_id) VALUES(?,?,?) ON CONFLICT DO NOTHING",owner,deckId,cardId);
    }
    @Transactional
    public void associateContent(UUID owner,UUID cardId,UUID contentId){
        ensureCard(owner,cardId);
        if(jdbc.queryForObject("SELECT COUNT(*) FROM app.learning_content WHERE owner_id=? AND id=? AND archived_at IS NULL",Integer.class,owner,contentId)==0)
            throw new EntityNotFoundException("Content not found");
        jdbc.update("INSERT INTO app.flashcard_content(owner_id,flashcard_id,content_id) VALUES(?,?,?) ON CONFLICT DO NOTHING",owner,cardId,contentId);
    }
    @Transactional
    public Attempt attempt(UUID owner,UUID cardId,AttemptRequest req){
        ensureCard(owner,cardId);
        String rating=req.rating()==null?"":req.rating().toUpperCase(Locale.ROOT);
        if(!Set.of("AGAIN","HARD","GOOD","EASY").contains(rating))throw bad("Rating must be AGAIN, HARD, GOOD or EASY");
        if(req.confidence()<1||req.confidence()>5||req.durationSeconds()<0)throw bad("Invalid confidence or duration");
        int days=switch(rating){case "AGAIN"->1;case "HARD"->2;case "GOOD"->4;default->7;};
        LocalDate next=LocalDate.now().plusDays(days);
        UUID id=UUID.randomUUID();
        jdbc.update("UPDATE app.flashcard SET next_review_date=?,updated_at=now() WHERE owner_id=? AND id=?",next,owner,cardId);
        return jdbc.query("""
            INSERT INTO app.flashcard_attempt(id,owner_id,flashcard_id,response_text,rating,confidence,duration_seconds,next_review_date)
            VALUES(?,?,?,?,?,?,?,?) RETURNING id,flashcard_id,rating,confidence,duration_seconds,next_review_date,attempted_at
            """,rs->{rs.next();return mapAttempt(rs);},id,owner,cardId,req.responseText(),rating,req.confidence(),req.durationSeconds(),next);
    }
    @Transactional(readOnly=true)
    public List<Attempt> attempts(UUID owner,UUID cardId){
        ensureCard(owner,cardId);
        return jdbc.query("""
            SELECT id,flashcard_id,rating,confidence,duration_seconds,next_review_date,attempted_at
            FROM app.flashcard_attempt WHERE owner_id=? AND flashcard_id=? ORDER BY attempted_at,id
            """,(rs,n)->mapAttempt(rs),owner,cardId);
    }
    @Transactional(readOnly=true)
    public Card getCard(UUID owner,UUID id){
        return jdbc.query("SELECT id,card_type,front,back,explanation,options_json,next_review_date FROM app.flashcard WHERE owner_id=? AND id=? AND archived_at IS NULL",
            rs->{if(!rs.next())throw new EntityNotFoundException("Flashcard not found");return mapCard(rs);},owner,id);
    }
    private Card mapCard(ResultSet rs)throws SQLException{return new Card(rs.getObject("id",UUID.class),rs.getString("card_type"),rs.getString("front"),
        rs.getString("back"),rs.getString("explanation"),rs.getString("options_json"),rs.getDate("next_review_date")==null?null:rs.getDate("next_review_date").toLocalDate());}
    private Attempt mapAttempt(ResultSet rs)throws SQLException{return new Attempt(rs.getObject("id",UUID.class),rs.getObject("flashcard_id",UUID.class),
        rs.getString("rating"),rs.getInt("confidence"),rs.getInt("duration_seconds"),rs.getDate("next_review_date").toLocalDate(),rs.getTimestamp("attempted_at").toInstant());}
    private String normalizeType(String t){String v=t==null?"QUESTION_ANSWER":t.toUpperCase(Locale.ROOT);if(!Set.of("QUESTION_ANSWER","CLOZE","TRUE_FALSE","MULTIPLE_CHOICE").contains(v))throw bad("Invalid flashcard type");return v;}
    private void ensureCard(UUID owner,UUID id){if(jdbc.queryForObject("SELECT COUNT(*) FROM app.flashcard WHERE owner_id=? AND id=? AND archived_at IS NULL",Integer.class,owner,id)==0)throw new EntityNotFoundException("Flashcard not found");}
    private void ensureDeck(UUID owner,UUID id){if(jdbc.queryForObject("SELECT COUNT(*) FROM app.flashcard_deck WHERE owner_id=? AND id=? AND archived_at IS NULL",Integer.class,owner,id)==0)throw new EntityNotFoundException("Deck not found");}
    private ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
}
