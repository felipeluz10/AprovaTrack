package br.com.aprovatrack.contests.presentation;

import br.com.aprovatrack.contests.application.ContestService;
import br.com.aprovatrack.identity.infrastructure.security.IdentityPrincipal;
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
@RequestMapping("/api")
public class ContestController {
    private final ContestService service;
    public ContestController(ContestService service){this.service=service;}
    public record ContestRequest(@NotBlank @Size(max=240) String name,@Size(max=180) String organization,
        @Size(max=180) String positionTitle,@Size(max=180) String examiningBoard,@Size(max=40) String sphere,
        @Size(max=180) String location,String administrativeStatus,Integer strategicPriority,Boolean primary){}
    public record ContestUpdateRequest(@NotBlank @Size(max=240) String name,@Size(max=180) String organization,
        @Size(max=180) String positionTitle,@Size(max=180) String examiningBoard,@Size(max=40) String sphere,
        @Size(max=180) String location,@NotBlank String administrativeStatus,Integer strategicPriority){}
    public record ContestResponse(UUID id,String name,String organization,String positionTitle,String examiningBoard,
        String sphere,String location,String administrativeStatus,int strategicPriority,boolean primary,Instant createdAt,Instant updatedAt){}
    public record NoticeRequest(@NotBlank @Size(max=240) String title,@Size(max=80) String noticeNumber,Integer publicationYear,
        @Size(max=2000) String sourceUrl,String notes){}
    public record NoticeResponse(UUID id,UUID contestId,String title,String noticeNumber,Integer publicationYear,String sourceUrl,String notes){}
    public record VersionRequest(@Size(max=120) String versionLabel,@DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate publicationDate,
        @Size(max=2000) String sourceUrl,String notes){}
    public record VersionResponse(UUID id,UUID noticeId,int versionNumber,String versionLabel,LocalDate publicationDate,
        String sourceUrl,String notes,String status,Instant createdAt,Instant publishedAt){}
    public record ItemRequest(UUID parentItemId,@Size(max=180) String stableKey,String itemType,@NotBlank String originalText,
        BigDecimal weight,Integer sequenceOrder){}
    public record ItemResponse(UUID id,UUID versionId,UUID parentItemId,String stableKey,String itemType,String originalText,
        BigDecimal weight,int sequenceOrder){}
    public record DifferenceResponse(String changeType,String stableKey,String beforeText,String afterText,String itemType){}
    private ContestResponse response(ContestService.Contest c){return new ContestResponse(c.id(),c.name(),c.organization(),c.positionTitle(),c.examiningBoard(),c.sphere(),c.location(),c.administrativeStatus(),c.strategicPriority(),c.primary(),c.createdAt(),c.updatedAt());}
    private NoticeResponse response(ContestService.Notice n){return new NoticeResponse(n.id(),n.contestId(),n.title(),n.noticeNumber(),n.publicationYear(),n.sourceUrl(),n.notes());}
    private VersionResponse response(ContestService.Version v){return new VersionResponse(v.id(),v.noticeId(),v.versionNumber(),v.versionLabel(),v.publicationDate(),v.sourceUrl(),v.notes(),v.status(),v.createdAt(),v.publishedAt());}
    private ItemResponse response(ContestService.Item i){return new ItemResponse(i.id(),i.versionId(),i.parentItemId(),i.stableKey(),i.itemType(),i.originalText(),i.weight(),i.sequenceOrder());}
    @GetMapping("/contests") public List<ContestResponse> contests(@AuthenticationPrincipal IdentityPrincipal u,@RequestParam(defaultValue="false") boolean includeArchived){return service.list(u.userId(),includeArchived).stream().map(this::response).toList();}
    @PostMapping("/contests") public ResponseEntity<ContestResponse> create(@AuthenticationPrincipal IdentityPrincipal u,@Valid @RequestBody ContestRequest b){return ResponseEntity.status(HttpStatus.CREATED).body(response(service.create(u.userId(),b.name(),b.organization(),b.positionTitle(),b.examiningBoard(),b.sphere(),b.location(),b.administrativeStatus(),b.strategicPriority(),Boolean.TRUE.equals(b.primary()))));}
    @GetMapping("/contests/{id}") public ContestResponse get(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID id){return response(service.get(u.userId(),id));}
    @PutMapping("/contests/{id}") public ContestResponse update(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID id,@Valid @RequestBody ContestUpdateRequest b){return response(service.update(u.userId(),id,b.name(),b.organization(),b.positionTitle(),b.examiningBoard(),b.sphere(),b.location(),b.administrativeStatus(),b.strategicPriority()));}
    @PutMapping("/contests/{id}/primary") public ResponseEntity<Void> primary(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID id){service.setPrimary(u.userId(),id);return ResponseEntity.noContent().build();}
    @PostMapping("/contests/{id}/archive") public ResponseEntity<Void> archive(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID id){service.archive(u.userId(),id);return ResponseEntity.noContent().build();}
    @PostMapping("/contests/{id}/reactivate") public ResponseEntity<Void> reactivate(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID id){service.reactivate(u.userId(),id);return ResponseEntity.noContent().build();}
    @GetMapping("/contests/{id}/notices") public List<NoticeResponse> notices(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID id){return service.notices(u.userId(),id).stream().map(this::response).toList();}
    @PostMapping("/contests/{id}/notices") public ResponseEntity<NoticeResponse> createNotice(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID id,@Valid @RequestBody NoticeRequest b){return ResponseEntity.status(HttpStatus.CREATED).body(response(service.createNotice(u.userId(),id,b.title(),b.noticeNumber(),b.publicationYear(),b.sourceUrl(),b.notes())));}
    @GetMapping("/notices/{id}/versions") public List<VersionResponse> versions(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID id){return service.versions(u.userId(),id).stream().map(this::response).toList();}
    @PostMapping("/notices/{id}/versions") public ResponseEntity<VersionResponse> createVersion(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID id,@RequestBody VersionRequest b){return ResponseEntity.status(HttpStatus.CREATED).body(response(service.createVersion(u.userId(),id,b.versionLabel(),b.publicationDate(),b.sourceUrl(),b.notes())));}
    @PostMapping("/notice-versions/{id}/items") public ResponseEntity<ItemResponse> addItem(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID id,@Valid @RequestBody ItemRequest b){return ResponseEntity.status(HttpStatus.CREATED).body(response(service.addItem(u.userId(),id,b.parentItemId(),b.stableKey(),b.itemType(),b.originalText(),b.weight(),b.sequenceOrder())));}
    @GetMapping("/notice-versions/{id}/items") public List<ItemResponse> items(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID id){return service.items(u.userId(),id).stream().map(this::response).toList();}
    @PutMapping("/notice-versions/{versionId}/items/{itemId}") public ItemResponse updateItem(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID versionId,@PathVariable UUID itemId,@Valid @RequestBody ItemRequest b){return response(service.updateItem(u.userId(),versionId,itemId,b.stableKey(),b.itemType(),b.originalText(),b.weight(),b.sequenceOrder()));}
    @DeleteMapping("/notice-versions/{versionId}/items/{itemId}") public ResponseEntity<Void> deleteItem(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID versionId,@PathVariable UUID itemId){service.deleteItem(u.userId(),versionId,itemId);return ResponseEntity.noContent().build();}
    @PostMapping("/notice-versions/{id}/publish") public VersionResponse publish(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID id){return response(service.publish(u.userId(),id));}
    @GetMapping("/notice-versions/compare") public List<DifferenceResponse> compare(@AuthenticationPrincipal IdentityPrincipal u,@RequestParam UUID before,@RequestParam UUID after){return service.compare(u.userId(),before,after).stream().map(d->new DifferenceResponse(d.changeType(),d.stableKey(),d.beforeText(),d.afterText(),d.itemType())).toList();}
}
