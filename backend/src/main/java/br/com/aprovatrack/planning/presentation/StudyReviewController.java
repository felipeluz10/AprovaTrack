package br.com.aprovatrack.planning.presentation;

import br.com.aprovatrack.identity.infrastructure.security.IdentityPrincipal;
import br.com.aprovatrack.planning.application.StudyReviewService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/reviews")
public class StudyReviewController {
    private final StudyReviewService service;
    public StudyReviewController(StudyReviewService service){this.service=service;}
    public record CreateRequest(@NotNull UUID contentId,UUID sourceActivityId,
        @NotNull @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate dueDate,String modality){}
    public record CompleteRequest(@Min(1) @Max(5) int performance,@Min(1) @Max(5) int difficulty,
        @Min(1) @Max(5) int confidence,@Min(0) int questionCount,@Min(0) int correctCount,
        @Min(0) int durationMinutes,@Size(max=1500) String notes){}
    public record PostponeRequest(@NotNull @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate dueDate){}
    @PostMapping
    public ResponseEntity<StudyReviewService.Review> create(@AuthenticationPrincipal IdentityPrincipal user,@Valid @RequestBody CreateRequest body){
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(user.userId(),
            new StudyReviewService.CreateRequest(body.contentId(),body.sourceActivityId(),body.dueDate(),body.modality())));
    }
    @GetMapping
    public List<StudyReviewService.Review> list(@AuthenticationPrincipal IdentityPrincipal user,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required=false) String status){return service.list(user.userId(),from,to,status);}
    @GetMapping("/{id}")
    public StudyReviewService.Review get(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id){return service.get(user.userId(),id);}
    @GetMapping("/{id}/attempts")
    public List<StudyReviewService.Attempt> attempts(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id){return service.attempts(user.userId(),id);}
    @PostMapping("/{id}/complete")
    public StudyReviewService.Review complete(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id,@Valid @RequestBody CompleteRequest body){
        return service.complete(user.userId(),id,new StudyReviewService.CompleteRequest(body.performance(),body.difficulty(),
            body.confidence(),body.questionCount(),body.correctCount(),body.durationMinutes(),body.notes()));
    }
    @PutMapping("/{id}/postpone")
    public StudyReviewService.Review postpone(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id,@Valid @RequestBody PostponeRequest body){
        return service.postpone(user.userId(),id,body.dueDate());
    }
    @PostMapping("/{id}/cancel")
    public StudyReviewService.Review cancel(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id){return service.cancel(user.userId(),id);}
}
