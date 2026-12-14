package br.com.aprovatrack.contests.presentation;

import br.com.aprovatrack.contests.application.NoticeMappingService;
import br.com.aprovatrack.identity.infrastructure.security.IdentityPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class NoticeMappingController {
    private final NoticeMappingService service;
    public NoticeMappingController(NoticeMappingService service){this.service=service;}
    public record CreateRequest(UUID contentId,UUID requiredDepthId,BigDecimal importanceWeight,String status,String origin,
        BigDecimal confidence,@Size(max=2000) String notes){}
    public record UpdateRequest(UUID contentId,UUID requiredDepthId,BigDecimal importanceWeight,@NotBlank String status,
        @NotBlank String origin,BigDecimal confidence,@Size(max=2000) String notes){}
    public record Response(UUID id,UUID noticeVersionId,UUID noticeItemId,UUID contentId,UUID requiredDepthId,
        BigDecimal importanceWeight,String status,String origin,BigDecimal confidence,String notes,String contentName,
        String itemText,Instant createdAt,Instant updatedAt){}
    private Response response(NoticeMappingService.Mapping m){return new Response(m.id(),m.noticeVersionId(),m.noticeItemId(),m.contentId(),
        m.requiredDepthId(),m.importanceWeight(),m.status(),m.origin(),m.confidence(),m.notes(),m.contentName(),m.itemText(),m.createdAt(),m.updatedAt());}
    @GetMapping("/notice-versions/{versionId}/mappings")
    public List<Response> byVersion(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID versionId){return service.byVersion(u.userId(),versionId).stream().map(this::response).toList();}
    @GetMapping("/notice-versions/{versionId}/items/{itemId}/mappings")
    public List<Response> byItem(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID versionId,@PathVariable UUID itemId){return service.byItem(u.userId(),versionId,itemId).stream().map(this::response).toList();}
    @PostMapping("/notice-versions/{versionId}/items/{itemId}/mappings")
    public ResponseEntity<Response> create(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID versionId,@PathVariable UUID itemId,@Valid @RequestBody CreateRequest b){
        var m=service.create(u.userId(),versionId,itemId,b.contentId(),b.requiredDepthId(),b.importanceWeight(),b.status(),b.origin(),b.confidence(),b.notes());
        return ResponseEntity.status(HttpStatus.CREATED).body(response(m));
    }
    @PutMapping("/notice-mappings/{id}")
    public Response update(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID id,@Valid @RequestBody UpdateRequest b){
        return response(service.update(u.userId(),id,b.contentId(),b.requiredDepthId(),b.importanceWeight(),b.status(),b.origin(),b.confidence(),b.notes()));
    }
    @DeleteMapping("/notice-mappings/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID id){service.delete(u.userId(),id);return ResponseEntity.noContent().build();}
    @GetMapping("/contents/{contentId}/notice-mappings")
    public List<Response> byContent(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID contentId){return service.byContent(u.userId(),contentId).stream().map(this::response).toList();}
}
