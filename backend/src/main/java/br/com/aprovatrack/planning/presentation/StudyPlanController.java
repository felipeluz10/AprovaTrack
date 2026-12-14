package br.com.aprovatrack.planning.presentation;

import br.com.aprovatrack.identity.infrastructure.security.IdentityPrincipal;
import br.com.aprovatrack.planning.application.StudyPlanService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/study-plans")
public class StudyPlanController {
    private final StudyPlanService service;
    public StudyPlanController(StudyPlanService service){this.service=service;}
    public record GenerateRequest(@NotNull @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate weekStart){}
    public record UpdateItemRequest(@NotNull @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate plannedDate,
        @NotNull Integer plannedMinutes,Integer sequenceOrder){}
    @PostMapping("/generate")
    public ResponseEntity<StudyPlanService.Plan> generate(@AuthenticationPrincipal IdentityPrincipal user,@Valid @RequestBody GenerateRequest body){
        return ResponseEntity.status(HttpStatus.CREATED).body(service.generate(user.userId(),body.weekStart()));
    }
    @GetMapping
    public List<StudyPlanService.Plan> list(@AuthenticationPrincipal IdentityPrincipal user,
        @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate weekStart){return service.list(user.userId(),weekStart);}
    @GetMapping("/{id}")
    public StudyPlanService.Plan get(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id){return service.get(user.userId(),id);}
    @PutMapping("/{id}/items/{itemId}")
    public StudyPlanService.Plan updateItem(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id,@PathVariable UUID itemId,
        @Valid @RequestBody UpdateItemRequest body){return service.updateItem(user.userId(),id,itemId,body.plannedDate(),body.plannedMinutes(),body.sequenceOrder());}
    @DeleteMapping("/{id}/items/{itemId}")
    public ResponseEntity<Void> deleteItem(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id,@PathVariable UUID itemId){
        service.deleteItem(user.userId(),id,itemId);return ResponseEntity.noContent().build();}
    @PostMapping("/{id}/approve")
    public StudyPlanService.Plan approve(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id){return service.approve(user.userId(),id);}
}
