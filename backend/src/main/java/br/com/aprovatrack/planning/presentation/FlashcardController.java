package br.com.aprovatrack.planning.presentation;

import br.com.aprovatrack.identity.infrastructure.security.IdentityPrincipal;
import br.com.aprovatrack.planning.application.FlashcardService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
public class FlashcardController {
    private final FlashcardService service;
    public FlashcardController(FlashcardService service){this.service=service;}
    public record DeckRequest(@NotBlank @Size(max=160) String name,@Size(max=1000) String description){}
    public record CardRequest(@NotBlank String cardType,@NotBlank String front,@NotBlank String back,String explanation,String optionsJson){}
    public record UpdateRequest(@NotBlank String front,@NotBlank String back,String explanation,String optionsJson){}
    public record AttemptRequest(String responseText,@NotBlank String rating,@Min(1) @Max(5) int confidence,@Min(0) int durationSeconds){}
    @PostMapping("/api/flashcard-decks")
    public ResponseEntity<FlashcardService.Deck> createDeck(@AuthenticationPrincipal IdentityPrincipal user,@Valid @RequestBody DeckRequest body){
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createDeck(user.userId(),new FlashcardService.CreateDeck(body.name(),body.description())));
    }
    @GetMapping("/api/flashcard-decks")
    public List<FlashcardService.Deck> decks(@AuthenticationPrincipal IdentityPrincipal user){return service.decks(user.userId());}
    @PostMapping("/api/flashcards")
    public ResponseEntity<FlashcardService.Card> create(@AuthenticationPrincipal IdentityPrincipal user,@Valid @RequestBody CardRequest body){
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createCard(user.userId(),new FlashcardService.CreateCard(body.cardType(),body.front(),body.back(),body.explanation(),body.optionsJson())));
    }
    @GetMapping("/api/flashcards")
    public List<FlashcardService.Card> cards(@AuthenticationPrincipal IdentityPrincipal user,@RequestParam(required=false) UUID deckId,
        @RequestParam(required=false) UUID contentId,@RequestParam(defaultValue="false") boolean dueOnly){
        return service.cards(user.userId(),deckId,contentId,dueOnly);
    }
    @GetMapping("/api/flashcards/{id}")
    public FlashcardService.Card get(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id){return service.getCard(user.userId(),id);}
    @PutMapping("/api/flashcards/{id}")
    public FlashcardService.Card update(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id,@Valid @RequestBody UpdateRequest body){
        return service.updateCard(user.userId(),id,new FlashcardService.UpdateCard(body.front(),body.back(),body.explanation(),body.optionsJson()));
    }
    @PutMapping("/api/flashcards/{id}/decks/{deckId}")
    public ResponseEntity<Void> deck(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id,@PathVariable UUID deckId){
        service.associateDeck(user.userId(),id,deckId);return ResponseEntity.noContent().build();
    }
    @PutMapping("/api/flashcards/{id}/contents/{contentId}")
    public ResponseEntity<Void> content(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id,@PathVariable UUID contentId){
        service.associateContent(user.userId(),id,contentId);return ResponseEntity.noContent().build();
    }
    @PostMapping("/api/flashcards/{id}/attempts")
    public ResponseEntity<FlashcardService.Attempt> attempt(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id,@Valid @RequestBody AttemptRequest body){
        return ResponseEntity.status(HttpStatus.CREATED).body(service.attempt(user.userId(),id,new FlashcardService.AttemptRequest(body.responseText(),body.rating(),body.confidence(),body.durationSeconds())));
    }
    @GetMapping("/api/flashcards/{id}/attempts")
    public List<FlashcardService.Attempt> attempts(@AuthenticationPrincipal IdentityPrincipal user,@PathVariable UUID id){return service.attempts(user.userId(),id);}
}
