package br.com.aprovatrack.library.presentation;

import br.com.aprovatrack.identity.infrastructure.security.IdentityPrincipal;
import br.com.aprovatrack.library.application.LibraryService;
import br.com.aprovatrack.library.infrastructure.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/library")
public class LibraryController {
    private final LibraryService library;
    public LibraryController(LibraryService library){this.library=library;}

    public record SaveRequest(@NotBlank @Size(max=120) String name,@Size(max=1000) String description){}
    public record ItemResponse(UUID id,String name,String description){}
    public record AssociationResponse(UUID categoryId,List<UUID> disciplineIds){}

    @GetMapping("/categories")
    public List<ItemResponse> categories(@AuthenticationPrincipal IdentityPrincipal user){
        return library.categories(user.userId()).stream().map(LibraryController::toResponse).toList();
    }
    @PostMapping("/categories")
    public ResponseEntity<ItemResponse> createCategory(@AuthenticationPrincipal IdentityPrincipal user,
            @Valid @RequestBody SaveRequest body){
        var item=library.createCategory(user.userId(),body.name(),body.description());
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(item));
    }
    @PutMapping("/categories/{id}")
    public ItemResponse updateCategory(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id,
            @Valid @RequestBody SaveRequest body){
        return toResponse(library.updateCategory(user.userId(),id,body.name(),body.description()));
    }
    @PostMapping("/categories/{id}/archive")
    public ResponseEntity<Void> archiveCategory(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id){
        library.archiveCategory(user.userId(),id);return ResponseEntity.noContent().build();
    }

    @GetMapping("/disciplines")
    public List<ItemResponse> disciplines(@AuthenticationPrincipal IdentityPrincipal user){
        return library.disciplines(user.userId()).stream().map(LibraryController::toResponse).toList();
    }
    @PostMapping("/disciplines")
    public ResponseEntity<ItemResponse> createDiscipline(@AuthenticationPrincipal IdentityPrincipal user,
            @Valid @RequestBody SaveRequest body){
        var item=library.createDiscipline(user.userId(),body.name(),body.description());
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(item));
    }
    @PutMapping("/disciplines/{id}")
    public ItemResponse updateDiscipline(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id,
            @Valid @RequestBody SaveRequest body){
        return toResponse(library.updateDiscipline(user.userId(),id,body.name(),body.description()));
    }
    @PostMapping("/disciplines/{id}/archive")
    public ResponseEntity<Void> archiveDiscipline(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id){
        library.archiveDiscipline(user.userId(),id);return ResponseEntity.noContent().build();
    }

    @PutMapping("/categories/{categoryId}/disciplines/{disciplineId}")
    public ResponseEntity<Void> associate(@AuthenticationPrincipal IdentityPrincipal user,
            @PathVariable UUID categoryId,@PathVariable UUID disciplineId){
        library.associate(user.userId(),categoryId,disciplineId);return ResponseEntity.noContent().build();
    }
    @DeleteMapping("/categories/{categoryId}/disciplines/{disciplineId}")
    public ResponseEntity<Void> disassociate(@AuthenticationPrincipal IdentityPrincipal user,
            @PathVariable UUID categoryId,@PathVariable UUID disciplineId){
        library.disassociate(user.userId(),categoryId,disciplineId);return ResponseEntity.noContent().build();
    }
    @GetMapping("/categories/{categoryId}/disciplines")
    public List<ItemResponse> categoryDisciplines(@AuthenticationPrincipal IdentityPrincipal user,
            @PathVariable UUID categoryId){
        return library.disciplinesForCategory(user.userId(),categoryId).stream().map(LibraryController::toResponse).toList();
    }

    private static ItemResponse toResponse(CategoryEntity e){return new ItemResponse(e.getId(),e.getName(),e.getDescription());}
    private static ItemResponse toResponse(DisciplineEntity e){return new ItemResponse(e.getId(),e.getName(),e.getDescription());}
}