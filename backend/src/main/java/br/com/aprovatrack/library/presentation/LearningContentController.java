package br.com.aprovatrack.library.presentation;

import br.com.aprovatrack.identity.infrastructure.security.IdentityPrincipal;
import br.com.aprovatrack.library.application.LearningContentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/library")
public class LearningContentController {
    private final LearningContentService contents;
    public LearningContentController(LearningContentService contents) { this.contents=contents; }

    public record SaveRequest(@NotBlank @Size(max=180) String name,@Size(max=2000) String description) {}
    public record ContentResponse(UUID id,String name,String description,Instant createdAt,Instant updatedAt) {}
    private ContentResponse response(LearningContentService.Content c) {
        return new ContentResponse(c.id(),c.name(),c.description(),c.createdAt(),c.updatedAt());
    }

    @GetMapping("/contents")
    public List<ContentResponse> list(@AuthenticationPrincipal IdentityPrincipal user,
            @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="30") int size,
            @RequestParam(required=false) String q) {
        return contents.list(user.userId(),page,size,q).stream().map(this::response).toList();
    }
    @PostMapping("/contents")
    public ResponseEntity<ContentResponse> create(@AuthenticationPrincipal IdentityPrincipal user,
            @Valid @RequestBody SaveRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(response(contents.create(user.userId(),body.name(),body.description())));
    }
    @GetMapping("/contents/{id}")
    public ContentResponse get(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id) {
        return response(contents.get(user.userId(),id));
    }
    @PutMapping("/contents/{id}")
    public ContentResponse update(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id,
            @Valid @RequestBody SaveRequest body) {
        return response(contents.update(user.userId(),id,body.name(),body.description()));
    }
    @PostMapping("/contents/{id}/archive")
    public ResponseEntity<Void> archive(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id) {
        contents.archive(user.userId(),id); return ResponseEntity.noContent().build();
    }
    @PostMapping("/contents/{id}/reactivate")
    public ResponseEntity<Void> reactivate(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id) {
        contents.reactivate(user.userId(),id); return ResponseEntity.noContent().build();
    }
    @GetMapping("/disciplines/{disciplineId}/contents")
    public List<ContentResponse> byDiscipline(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID disciplineId) {
        return contents.byDiscipline(user.userId(),disciplineId).stream().map(this::response).toList();
    }
    @PutMapping("/disciplines/{disciplineId}/contents/{contentId}")
    public ResponseEntity<Void> associate(@AuthenticationPrincipal IdentityPrincipal user,
            @PathVariable UUID disciplineId,@PathVariable UUID contentId) {
        contents.associateDiscipline(user.userId(),disciplineId,contentId); return ResponseEntity.noContent().build();
    }
    @DeleteMapping("/disciplines/{disciplineId}/contents/{contentId}")
    public ResponseEntity<Void> disassociate(@AuthenticationPrincipal IdentityPrincipal user,
            @PathVariable UUID disciplineId,@PathVariable UUID contentId) {
        contents.disassociateDiscipline(user.userId(),disciplineId,contentId); return ResponseEntity.noContent().build();
    }
    @GetMapping("/contents/{id}/parents")
    public List<ContentResponse> parents(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id) {
        return contents.parents(user.userId(),id).stream().map(this::response).toList();
    }
    @GetMapping("/contents/{id}/children")
    public List<ContentResponse> children(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id) {
        return contents.children(user.userId(),id).stream().map(this::response).toList();
    }
    @PutMapping("/contents/{parentId}/children/{childId}")
    public ResponseEntity<Void> addChild(@AuthenticationPrincipal IdentityPrincipal user,
            @PathVariable UUID parentId,@PathVariable UUID childId) {
        contents.addChild(user.userId(),parentId,childId); return ResponseEntity.noContent().build();
    }
    @DeleteMapping("/contents/{parentId}/children/{childId}")
    public ResponseEntity<Void> removeChild(@AuthenticationPrincipal IdentityPrincipal user,
            @PathVariable UUID parentId,@PathVariable UUID childId) {
        contents.removeChild(user.userId(),parentId,childId); return ResponseEntity.noContent().build();
    }
}
