package br.com.aprovatrack.library.presentation;

import br.com.aprovatrack.identity.infrastructure.security.IdentityPrincipal;
import br.com.aprovatrack.library.application.StudyMaterialService;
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
@RequestMapping("/api/library")
public class StudyMaterialController {
    private final StudyMaterialService materials;
    public StudyMaterialController(StudyMaterialService materials) { this.materials=materials; }
    public record SaveRequest(@NotBlank @Size(max=240) String title,@NotBlank String type,
        @Size(max=180) String authorOrganization,@Size(max=2000) String description,@Size(max=2000) String externalUrl,
        @Size(max=120) String editionVersion,@Size(max=20) String languageCode,String notes) {}
    public record AssociationRequest(String role,Integer sequenceOrder,@Size(max=1000) String recommendationNote) {}
    public record ProgressRequest(@NotBlank String status,Integer progressPercent) {}
    public record MaterialResponse(UUID id,String title,String type,String authorOrganization,String description,String externalUrl,
        String editionVersion,String languageCode,String notes,Instant createdAt,Instant updatedAt) {}
    public record AssociationResponse(UUID materialId,UUID contentId,UUID depthId,String role,int sequenceOrder,
        String recommendationNote,String title,String type) {}
    public record ProgressResponse(String status,int progressPercent,Instant updatedAt) {}
    private MaterialResponse response(StudyMaterialService.Material m) {
        return new MaterialResponse(m.id(),m.title(),m.type(),m.authorOrganization(),m.description(),m.externalUrl(),
            m.editionVersion(),m.languageCode(),m.notes(),m.createdAt(),m.updatedAt());
    }
    private AssociationResponse response(StudyMaterialService.Association a) {
        return new AssociationResponse(a.materialId(),a.contentId(),a.depthId(),a.role(),a.sequenceOrder(),a.recommendationNote(),a.title(),a.type());
    }
    private ProgressResponse response(StudyMaterialService.Progress p) { return new ProgressResponse(p.status(),p.progressPercent(),p.updatedAt()); }

    @GetMapping("/materials")
    public List<MaterialResponse> list(@AuthenticationPrincipal IdentityPrincipal user,@RequestParam(defaultValue="0") int page,
        @RequestParam(defaultValue="30") int size,@RequestParam(required=false) String q,@RequestParam(required=false) String type) {
        return materials.list(user.userId(),page,size,q,type).stream().map(this::response).toList();
    }
    @PostMapping("/materials")
    public ResponseEntity<MaterialResponse> create(@AuthenticationPrincipal IdentityPrincipal user,@Valid @RequestBody SaveRequest b) {
        var m=materials.create(user.userId(),b.title(),b.type(),b.authorOrganization(),b.description(),b.externalUrl(),b.editionVersion(),b.languageCode(),b.notes());
        return ResponseEntity.status(HttpStatus.CREATED).body(response(m));
    }
    @GetMapping("/materials/{id}")
    public MaterialResponse get(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id) { return response(materials.get(user.userId(),id)); }
    @PutMapping("/materials/{id}")
    public MaterialResponse update(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id,@Valid @RequestBody SaveRequest b) {
        return response(materials.update(user.userId(),id,b.title(),b.type(),b.authorOrganization(),b.description(),b.externalUrl(),b.editionVersion(),b.languageCode(),b.notes()));
    }
    @PostMapping("/materials/{id}/archive")
    public ResponseEntity<Void> archive(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id) { materials.archive(user.userId(),id); return ResponseEntity.noContent().build(); }
    @PostMapping("/materials/{id}/reactivate")
    public ResponseEntity<Void> reactivate(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id) { materials.reactivate(user.userId(),id); return ResponseEntity.noContent().build(); }

    @GetMapping("/contents/{contentId}/materials")
    public List<AssociationResponse> byContent(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID contentId) {
        return materials.byContent(user.userId(),contentId).stream().map(this::response).toList();
    }
    @PutMapping("/contents/{contentId}/materials/{materialId}")
    public ResponseEntity<Void> associateContent(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID contentId,
        @PathVariable UUID materialId,@RequestBody(required=false) AssociationRequest b) {
        materials.associateContent(user.userId(),contentId,materialId,b==null?null:b.role(),b==null?null:b.sequenceOrder(),b==null?null:b.recommendationNote());
        return ResponseEntity.noContent().build();
    }
    @DeleteMapping("/contents/{contentId}/materials/{materialId}")
    public ResponseEntity<Void> removeContent(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID contentId,@PathVariable UUID materialId) {
        materials.removeContentAssociation(user.userId(),contentId,materialId); return ResponseEntity.noContent().build();
    }
    @GetMapping("/depths/{depthId}/materials")
    public List<AssociationResponse> byDepth(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID depthId) {
        return materials.byDepth(user.userId(),depthId).stream().map(this::response).toList();
    }
    @PutMapping("/depths/{depthId}/materials/{materialId}")
    public ResponseEntity<Void> associateDepth(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID depthId,
        @PathVariable UUID materialId,@RequestBody(required=false) AssociationRequest b) {
        materials.associateDepth(user.userId(),depthId,materialId,b==null?null:b.role(),b==null?null:b.sequenceOrder(),b==null?null:b.recommendationNote());
        return ResponseEntity.noContent().build();
    }
    @DeleteMapping("/depths/{depthId}/materials/{materialId}")
    public ResponseEntity<Void> removeDepth(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID depthId,@PathVariable UUID materialId) {
        materials.removeDepthAssociation(user.userId(),depthId,materialId); return ResponseEntity.noContent().build();
    }
    @GetMapping("/materials/{id}/progress")
    public ProgressResponse globalProgress(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id) { return response(materials.globalProgress(user.userId(),id)); }
    @PutMapping("/materials/{id}/progress")
    public ProgressResponse updateGlobal(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id,@Valid @RequestBody ProgressRequest b) {
        return response(materials.updateProgress(user.userId(),id,b.status(),b.progressPercent(),null));
    }
    @GetMapping("/contents/{contentId}/materials/{materialId}/progress")
    public ProgressResponse contentProgress(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID contentId,@PathVariable UUID materialId) {
        return response(materials.contentProgress(user.userId(),contentId,materialId));
    }
    @PutMapping("/contents/{contentId}/materials/{materialId}/progress")
    public ProgressResponse updateContentProgress(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID contentId,
        @PathVariable UUID materialId,@Valid @RequestBody ProgressRequest b) {
        return response(materials.updateProgress(user.userId(),materialId,b.status(),b.progressPercent(),contentId));
    }
}
