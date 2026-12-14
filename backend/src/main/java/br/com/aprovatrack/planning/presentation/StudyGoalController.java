package br.com.aprovatrack.planning.presentation;

import br.com.aprovatrack.identity.infrastructure.security.IdentityPrincipal;
import br.com.aprovatrack.planning.application.StudyGoalService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/study-goals")
public class StudyGoalController {
    private final StudyGoalService service;
    public StudyGoalController(StudyGoalService service){this.service=service;}
    public record CreateRequest(UUID parentGoalId,UUID contestId,UUID disciplineId,UUID contentId,@NotBlank @Size(max=180) String title,
        @Size(max=2000) String description,@NotBlank String type,@NotBlank String periodType,
        @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate startDate,@DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate endDate,
        BigDecimal targetValue,@NotBlank String unit){}
    public record UpdateRequest(UUID contestId,UUID disciplineId,UUID contentId,@NotBlank @Size(max=180) String title,
        @Size(max=2000) String description,@NotBlank String type,@NotBlank String periodType,
        @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate startDate,@DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate endDate,
        BigDecimal targetValue,@NotBlank String unit,@NotBlank String status){}
    public record ProgressRequest(BigDecimal measuredValue,@Size(max=1000) String note,
        @DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME) Instant measuredAt){}
    public record GoalResponse(UUID id,UUID parentGoalId,UUID contestId,UUID disciplineId,UUID contentId,String title,String description,
        String type,String periodType,LocalDate startDate,LocalDate endDate,BigDecimal targetValue,String unit,String status,
        BigDecimal currentProgress,BigDecimal completionPercent){}
    public record ProgressResponse(UUID id,UUID goalId,Instant measuredAt,BigDecimal measuredValue,String note){}
    private GoalResponse response(StudyGoalService.Goal g){return new GoalResponse(g.id(),g.parentGoalId(),g.contestId(),g.disciplineId(),g.contentId(),
        g.title(),g.description(),g.type(),g.periodType(),g.startDate(),g.endDate(),g.targetValue(),g.unit(),g.status(),g.currentProgress(),g.completionPercent());}
    private ProgressResponse response(StudyGoalService.Progress p){return new ProgressResponse(p.id(),p.goalId(),p.measuredAt(),p.measuredValue(),p.note());}
    @GetMapping public List<GoalResponse> list(@AuthenticationPrincipal IdentityPrincipal u,@RequestParam(required=false) String status,
        @RequestParam(required=false) UUID contestId,@RequestParam(required=false) UUID disciplineId,@RequestParam(required=false) UUID contentId){
        return service.list(u.userId(),status,contestId,disciplineId,contentId).stream().map(this::response).toList();
    }
    @PostMapping public ResponseEntity<GoalResponse> create(@AuthenticationPrincipal IdentityPrincipal u,@Valid @RequestBody CreateRequest b){
        return ResponseEntity.status(HttpStatus.CREATED).body(response(service.create(u.userId(),b.parentGoalId(),b.contestId(),b.disciplineId(),b.contentId(),
            b.title(),b.description(),b.type(),b.periodType(),b.startDate(),b.endDate(),b.targetValue(),b.unit())));
    }
    @GetMapping("/{id}") public GoalResponse get(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID id){return response(service.get(u.userId(),id));}
    @PutMapping("/{id}") public GoalResponse update(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID id,@Valid @RequestBody UpdateRequest b){
        return response(service.update(u.userId(),id,b.contestId(),b.disciplineId(),b.contentId(),b.title(),b.description(),b.type(),b.periodType(),
            b.startDate(),b.endDate(),b.targetValue(),b.unit(),b.status()));
    }
    @PostMapping("/{id}/archive") public ResponseEntity<Void> archive(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID id){service.archive(u.userId(),id);return ResponseEntity.noContent().build();}
    @GetMapping("/{id}/children") public List<GoalResponse> children(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID id){return service.children(u.userId(),id).stream().map(this::response).toList();}
    @GetMapping("/{id}/progress") public List<ProgressResponse> history(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID id){return service.progressHistory(u.userId(),id).stream().map(this::response).toList();}
    @PostMapping("/{id}/progress") public ResponseEntity<ProgressResponse> addProgress(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID id,@Valid @RequestBody ProgressRequest b){
        return ResponseEntity.status(HttpStatus.CREATED).body(response(service.addProgress(u.userId(),id,b.measuredValue(),b.note(),b.measuredAt())));
    }
}
