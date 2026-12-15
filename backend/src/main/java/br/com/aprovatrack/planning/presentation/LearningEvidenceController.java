package br.com.aprovatrack.planning.presentation;

import br.com.aprovatrack.identity.infrastructure.security.IdentityPrincipal;
import br.com.aprovatrack.planning.application.LearningEvidenceService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.*;

@RestController
public class LearningEvidenceController {
    private final LearningEvidenceService service;
    public LearningEvidenceController(LearningEvidenceService service){this.service=service;}
    public record QuestionRequest(@Min(1) int questionCount,@Min(0) int correctCount,@Min(0) int incorrectCount,
        @Size(max=160) String source){}
    public record AssessmentRequest(@Min(1) @Max(5) int difficulty,@Min(1) @Max(5) int perceivedPerformance,
        @Min(1) @Max(5) int confidence,@Size(max=2000) String notes){}
    @PostMapping("/api/activities/{id}/question-results")
    public ResponseEntity<LearningEvidenceService.QuestionResult> questions(@AuthenticationPrincipal IdentityPrincipal user,
        @PathVariable UUID id,@Valid @RequestBody QuestionRequest body){
        return ResponseEntity.status(HttpStatus.CREATED).body(service.recordQuestions(user.userId(),id,
            new LearningEvidenceService.QuestionRequest(body.questionCount(),body.correctCount(),body.incorrectCount(),body.source())));
    }
    @PostMapping("/api/activities/{id}/self-assessments")
    public ResponseEntity<LearningEvidenceService.SelfAssessment> assessment(@AuthenticationPrincipal IdentityPrincipal user,
        @PathVariable UUID id,@Valid @RequestBody AssessmentRequest body){
        return ResponseEntity.status(HttpStatus.CREATED).body(service.recordAssessment(user.userId(),id,
            new LearningEvidenceService.AssessmentRequest(body.difficulty(),body.perceivedPerformance(),body.confidence(),body.notes())));
    }
    @GetMapping("/api/activities/{id}/learning-evidence")
    public LearningEvidenceService.Evidence evidence(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id){
        return service.getActivityEvidence(user.userId(),id);
    }
    @GetMapping("/api/learning-performance")
    public List<LearningEvidenceService.Performance> performance(@AuthenticationPrincipal IdentityPrincipal user,
        @RequestParam(required=false) UUID contentId,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate to){
        return service.performance(user.userId(),contentId,from,to);
    }
}
