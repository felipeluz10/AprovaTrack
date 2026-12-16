package br.com.aprovatrack.planning.presentation;

import br.com.aprovatrack.identity.infrastructure.security.IdentityPrincipal;
import br.com.aprovatrack.planning.application.StudyActivityService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
public class StudyActivityController {
    private final StudyActivityService service;
    public StudyActivityController(StudyActivityService service){this.service=service;}
    public record StatusRequest(@NotBlank String status){}
    @PostMapping("/api/study-plans/{planId}/activities")
    public List<StudyActivityService.Activity> create(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID planId){
        return service.createFromApprovedPlan(user.userId(),planId);
    }
    @GetMapping("/api/activities")
    public List<StudyActivityService.Activity> list(@AuthenticationPrincipal IdentityPrincipal user,
        @RequestParam(required=false) UUID planId,@RequestParam(required=false) String status){
        return service.list(user.userId(),planId,status);
    }
    @GetMapping("/api/activities/{id}/current-session")
    public StudyActivityService.Session currentSession(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id){
        return service.getCurrentSession(user.userId(),id);
    }
    @GetMapping("/api/activities/{id}")
    public StudyActivityService.Activity get(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id){
        return service.get(user.userId(),id);
    }
    @PutMapping("/api/activities/{id}/status")
    public StudyActivityService.Activity status(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id,@Valid @RequestBody StatusRequest body){
        return service.changeStatus(user.userId(),id,body.status());
    }
    @PostMapping("/api/activities/{id}/sessions")
    public ResponseEntity<StudyActivityService.Session> start(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id){
        return ResponseEntity.status(HttpStatus.CREATED).body(service.start(user.userId(),id));
    }
    @PostMapping("/api/study-sessions/{id}/heartbeat")
    public StudyActivityService.Session heartbeat(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id){return service.heartbeat(user.userId(),id);}
    @PostMapping("/api/study-sessions/{id}/pause")
    public StudyActivityService.Session pause(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id){return service.pause(user.userId(),id);}
    @PostMapping("/api/study-sessions/{id}/resume")
    public StudyActivityService.Session resume(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id){return service.resume(user.userId(),id);}
    @PostMapping("/api/study-sessions/{id}/finish")
    public StudyActivityService.Session finish(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id){return service.finish(user.userId(),id);}
    @GetMapping("/api/study-sessions/{id}")
    public StudyActivityService.Session session(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id){return service.getSession(user.userId(),id);}
}
