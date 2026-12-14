package br.com.aprovatrack.professional.presentation;

import br.com.aprovatrack.identity.infrastructure.security.IdentityPrincipal;
import br.com.aprovatrack.professional.application.ProfessionalProfileService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/profile")
public class ProfessionalProfileController {
    private final ProfessionalProfileService service;
    public ProfessionalProfileController(ProfessionalProfileService service){this.service=service;}
    public record GoalRequest(@NotBlank @Size(max=180) String title,@Size(max=80) String area,@Size(max=2000) String description,
        Integer priority,String status,@DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate targetDate,Boolean primary){}
    public record GoalUpdateRequest(@NotBlank @Size(max=180) String title,@Size(max=80) String area,@Size(max=2000) String description,
        Integer priority,@NotBlank String status,@DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate targetDate){}
    public record GoalResponse(UUID id,String title,String area,String description,int priority,String status,LocalDate targetDate,boolean primary){}
    public record SettingsRequest(@NotBlank String availabilityType,Integer weeklyMaxMinutes,Integer dailyTargetMinutes,Integer dailyMaxMinutes,Integer bufferPercent){}
    public record SettingsResponse(String availabilityType,int weeklyMaxMinutes,int dailyTargetMinutes,int dailyMaxMinutes,int bufferPercent){}
    public record WindowRequest(int dayOfWeek,@DateTimeFormat(iso=DateTimeFormat.ISO.TIME) LocalTime startTime,
        @DateTimeFormat(iso=DateTimeFormat.ISO.TIME) LocalTime endTime,@NotBlank String preference){}
    public record WindowResponse(UUID id,int dayOfWeek,LocalTime startTime,LocalTime endTime,String preference){}
    public record RestDayRequest(int dayOfWeek,boolean rest){}
    public record ExceptionRequest(@DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate date,@NotBlank String type,
        @DateTimeFormat(iso=DateTimeFormat.ISO.TIME) LocalTime startTime,@DateTimeFormat(iso=DateTimeFormat.ISO.TIME) LocalTime endTime,
        @Size(max=1000) String note){}
    public record ExceptionResponse(UUID id,LocalDate date,String type,LocalTime startTime,LocalTime endTime,String note){}
    private GoalResponse response(ProfessionalProfileService.Goal g){return new GoalResponse(g.id(),g.title(),g.area(),g.description(),g.priority(),g.status(),g.targetDate(),g.primary());}
    private SettingsResponse response(ProfessionalProfileService.Settings s){return new SettingsResponse(s.availabilityType(),s.weeklyMaxMinutes(),s.dailyTargetMinutes(),s.dailyMaxMinutes(),s.bufferPercent());}
    private WindowResponse response(ProfessionalProfileService.Window w){return new WindowResponse(w.id(),w.dayOfWeek(),w.startTime(),w.endTime(),w.preference());}
    private ExceptionResponse response(ProfessionalProfileService.ExceptionDay e){return new ExceptionResponse(e.id(),e.date(),e.type(),e.startTime(),e.endTime(),e.note());}

    @GetMapping("/goals") public List<GoalResponse> goals(@AuthenticationPrincipal IdentityPrincipal u){return service.goals(u.userId()).stream().map(this::response).toList();}
    @PostMapping("/goals") public ResponseEntity<GoalResponse> createGoal(@AuthenticationPrincipal IdentityPrincipal u,@Valid @RequestBody GoalRequest b){return ResponseEntity.status(HttpStatus.CREATED).body(response(service.createGoal(u.userId(),b.title(),b.area(),b.description(),b.priority(),b.status(),b.targetDate(),Boolean.TRUE.equals(b.primary()))));}
    @PutMapping("/goals/{id}") public GoalResponse updateGoal(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID id,@Valid @RequestBody GoalUpdateRequest b){return response(service.updateGoal(u.userId(),id,b.title(),b.area(),b.description(),b.priority(),b.status(),b.targetDate()));}
    @PutMapping("/goals/{id}/primary") public ResponseEntity<Void> primaryGoal(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID id){service.setPrimaryGoal(u.userId(),id);return ResponseEntity.noContent().build();}
    @PostMapping("/goals/{id}/archive") public ResponseEntity<Void> archiveGoal(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID id){service.archiveGoal(u.userId(),id);return ResponseEntity.noContent().build();}

    @GetMapping("/availability") public SettingsResponse settings(@AuthenticationPrincipal IdentityPrincipal u){return response(service.settings(u.userId()));}
    @PutMapping("/availability") public SettingsResponse saveSettings(@AuthenticationPrincipal IdentityPrincipal u,@Valid @RequestBody SettingsRequest b){return response(service.saveSettings(u.userId(),b.availabilityType(),b.weeklyMaxMinutes(),b.dailyTargetMinutes(),b.dailyMaxMinutes(),b.bufferPercent()));}
    @GetMapping("/availability/windows") public List<WindowResponse> windows(@AuthenticationPrincipal IdentityPrincipal u){return service.windows(u.userId()).stream().map(this::response).toList();}
    @PostMapping("/availability/windows") public ResponseEntity<WindowResponse> addWindow(@AuthenticationPrincipal IdentityPrincipal u,@Valid @RequestBody WindowRequest b){return ResponseEntity.status(HttpStatus.CREATED).body(response(service.addWindow(u.userId(),b.dayOfWeek(),b.startTime(),b.endTime(),b.preference())));}
    @DeleteMapping("/availability/windows/{id}") public ResponseEntity<Void> deleteWindow(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID id){service.deleteWindow(u.userId(),id);return ResponseEntity.noContent().build();}
    @GetMapping("/availability/rest-days") public List<Integer> restDays(@AuthenticationPrincipal IdentityPrincipal u){return service.restDays(u.userId());}
    @PutMapping("/availability/rest-days") public ResponseEntity<Void> restDay(@AuthenticationPrincipal IdentityPrincipal u,@RequestBody RestDayRequest b){service.setRestDay(u.userId(),b.dayOfWeek(),b.rest());return ResponseEntity.noContent().build();}
    @GetMapping("/availability/exceptions") public List<ExceptionResponse> exceptions(@AuthenticationPrincipal IdentityPrincipal u){return service.exceptions(u.userId()).stream().map(this::response).toList();}
    @PostMapping("/availability/exceptions") public ResponseEntity<ExceptionResponse> addException(@AuthenticationPrincipal IdentityPrincipal u,@Valid @RequestBody ExceptionRequest b){return ResponseEntity.status(HttpStatus.CREATED).body(response(service.addException(u.userId(),b.date(),b.type(),b.startTime(),b.endTime(),b.note())));}
    @DeleteMapping("/availability/exceptions/{id}") public ResponseEntity<Void> deleteException(@AuthenticationPrincipal IdentityPrincipal u,@PathVariable UUID id){service.deleteException(u.userId(),id);return ResponseEntity.noContent().build();}
}
