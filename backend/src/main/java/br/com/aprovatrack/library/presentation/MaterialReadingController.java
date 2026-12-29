package br.com.aprovatrack.library.presentation;

import br.com.aprovatrack.identity.infrastructure.security.IdentityPrincipal;
import br.com.aprovatrack.library.application.MaterialReadingService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/library/materials/{materialId}")
public class MaterialReadingController {
    private final MaterialReadingService reading;
    public MaterialReadingController(MaterialReadingService reading){this.reading=reading;}

    public record PositionRequest(Integer pageNumber,@Size(max=1000) String locator,Integer progressPercent) {}
    public record PositionResponse(UUID id,UUID materialId,UUID contentId,Integer pageNumber,String locator,int progressPercent,Instant updatedAt) {}
    public record SessionResponse(UUID id,UUID materialId,UUID contentId,String status,Instant startedAt,Instant pausedAt,Instant endedAt,long activeSeconds) {}
    public record AnnotationRequest(Integer pageNumber,@Size(max=1000) String locator,@NotBlank String body) {}
    public record AnnotationResponse(UUID id,UUID materialId,UUID contentId,Integer pageNumber,String locator,String body,Instant createdAt,Instant updatedAt) {}

    private PositionResponse response(MaterialReadingService.Position p){return new PositionResponse(p.id(),p.materialId(),p.contentId(),p.pageNumber(),p.locator(),p.progressPercent(),p.updatedAt());}
    private SessionResponse response(MaterialReadingService.Session s){return new SessionResponse(s.id(),s.materialId(),s.contentId(),s.status(),s.startedAt(),s.pausedAt(),s.endedAt(),s.activeSeconds());}
    private AnnotationResponse response(MaterialReadingService.Annotation a){return new AnnotationResponse(a.id(),a.materialId(),a.contentId(),a.pageNumber(),a.locator(),a.body(),a.createdAt(),a.updatedAt());}

    @GetMapping("/reading-position")
    public PositionResponse position(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID materialId,@RequestParam(required=false) UUID contentId){
        return response(reading.position(user.userId(),materialId,contentId));
    }
    @PutMapping("/reading-position")
    public PositionResponse savePosition(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID materialId,
        @RequestParam(required=false) UUID contentId,@Valid @RequestBody PositionRequest body){
        return response(reading.savePosition(user.userId(),materialId,contentId,body.pageNumber(),body.locator(),body.progressPercent()));
    }
    @PostMapping("/reading-sessions")
    public ResponseEntity<SessionResponse> start(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID materialId,@RequestParam(required=false) UUID contentId){
        return ResponseEntity.status(HttpStatus.CREATED).body(response(reading.start(user.userId(),materialId,contentId)));
    }
    @GetMapping("/reading-sessions/current")
    public ResponseEntity<SessionResponse> current(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID materialId){
        var s=reading.current(user.userId(),materialId);return s==null?ResponseEntity.noContent().build():ResponseEntity.ok(response(s));
    }
    @GetMapping("/reading-sessions")
    public List<SessionResponse> history(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID materialId){
        return reading.history(user.userId(),materialId).stream().map(this::response).toList();
    }
    @PostMapping("/reading-sessions/{sessionId}/pause")
    public SessionResponse pause(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID materialId,@PathVariable UUID sessionId){
        return response(reading.pause(user.userId(),materialId,sessionId));
    }
    @PostMapping("/reading-sessions/{sessionId}/resume")
    public SessionResponse resume(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID materialId,@PathVariable UUID sessionId){
        return response(reading.resume(user.userId(),materialId,sessionId));
    }
    @PostMapping("/reading-sessions/{sessionId}/finish")
    public SessionResponse finish(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID materialId,@PathVariable UUID sessionId){
        return response(reading.finish(user.userId(),materialId,sessionId));
    }
    @GetMapping("/annotations")
    public List<AnnotationResponse> annotations(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID materialId,@RequestParam(required=false) UUID contentId){
        return reading.annotations(user.userId(),materialId,contentId).stream().map(this::response).toList();
    }
    @PostMapping("/annotations")
    public ResponseEntity<AnnotationResponse> createAnnotation(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID materialId,
        @RequestParam(required=false) UUID contentId,@Valid @RequestBody AnnotationRequest body){
        return ResponseEntity.status(HttpStatus.CREATED).body(response(reading.createAnnotation(user.userId(),materialId,contentId,body.pageNumber(),body.locator(),body.body())));
    }
    @PutMapping("/annotations/{annotationId}")
    public AnnotationResponse updateAnnotation(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID materialId,@PathVariable UUID annotationId,
        @Valid @RequestBody AnnotationRequest body){
        return response(reading.updateAnnotation(user.userId(),materialId,annotationId,body.pageNumber(),body.locator(),body.body()));
    }
    @DeleteMapping("/annotations/{annotationId}")
    public ResponseEntity<Void> archiveAnnotation(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID materialId,@PathVariable UUID annotationId){
        reading.archiveAnnotation(user.userId(),materialId,annotationId);return ResponseEntity.noContent().build();
    }
}
