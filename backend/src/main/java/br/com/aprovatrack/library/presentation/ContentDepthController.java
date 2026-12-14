package br.com.aprovatrack.library.presentation;

import br.com.aprovatrack.identity.infrastructure.security.IdentityPrincipal;
import br.com.aprovatrack.library.application.ContentDepthService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/library")
public class ContentDepthController {
    private final ContentDepthService depths;
    public ContentDepthController(ContentDepthService depths) { this.depths = depths; }

    public record CreateDepthRequest(@NotBlank @Size(max=40) String code, @NotBlank @Size(max=100) String name,
            Integer sequenceOrder, @Size(max=1000) String description, @Size(max=2000) String masteryCriteria) {}
    public record CreateObjectiveRequest(@NotBlank @Size(max=1000) String description, Integer sequenceOrder) {}
    public record DepthResponse(UUID id, UUID contentId, String code, String name, int sequenceOrder,
            String description, String masteryCriteria) {}
    public record ObjectiveResponse(UUID id, UUID depthId, String description, int sequenceOrder) {}
    private DepthResponse depthResponse(ContentDepthService.Depth d) {
        return new DepthResponse(d.id(),d.contentId(),d.code(),d.name(),d.sequenceOrder(),d.description(),d.masteryCriteria());
    }
    private ObjectiveResponse objectiveResponse(ContentDepthService.Objective o) {
        return new ObjectiveResponse(o.id(),o.depthId(),o.description(),o.sequenceOrder());
    }

    @GetMapping("/contents/{contentId}/depths")
    public List<DepthResponse> list(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID contentId) {
        return depths.list(user.userId(),contentId).stream().map(this::depthResponse).toList();
    }
    @PostMapping("/contents/{contentId}/depths/defaults")
    public ResponseEntity<Void> defaults(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID contentId) {
        depths.createDefaults(user.userId(),contentId); return ResponseEntity.noContent().build();
    }
    @PostMapping("/contents/{contentId}/depths")
    public ResponseEntity<DepthResponse> create(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID contentId,
            @Valid @RequestBody CreateDepthRequest body) {
        var result=depths.create(user.userId(),contentId,body.code(),body.name(),body.sequenceOrder(),body.description(),body.masteryCriteria());
        return ResponseEntity.status(HttpStatus.CREATED).body(depthResponse(result));
    }
    @GetMapping("/depths/{depthId}/objectives")
    public List<ObjectiveResponse> objectives(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID depthId) {
        return depths.objectives(user.userId(),depthId).stream().map(this::objectiveResponse).toList();
    }
    @PostMapping("/depths/{depthId}/objectives")
    public ResponseEntity<ObjectiveResponse> addObjective(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID depthId,
            @Valid @RequestBody CreateObjectiveRequest body) {
        var result=depths.addObjective(user.userId(),depthId,body.description(),body.sequenceOrder());
        return ResponseEntity.status(HttpStatus.CREATED).body(objectiveResponse(result));
    }
    @GetMapping("/depths/{depthId}/prerequisites")
    public List<DepthResponse> prerequisites(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID depthId) {
        return depths.prerequisites(user.userId(),depthId).stream().map(this::depthResponse).toList();
    }
    @PutMapping("/depths/{depthId}/prerequisites/{prerequisiteId}")
    public ResponseEntity<Void> addPrerequisite(@AuthenticationPrincipal IdentityPrincipal user,
            @PathVariable UUID depthId,@PathVariable UUID prerequisiteId) {
        depths.addPrerequisite(user.userId(),prerequisiteId,depthId); return ResponseEntity.noContent().build();
    }
}
