package br.com.aprovatrack.planning.presentation;

import br.com.aprovatrack.identity.infrastructure.security.IdentityPrincipal;
import br.com.aprovatrack.planning.application.DashboardService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {
    private final DashboardService service;
    public DashboardController(DashboardService service){this.service=service;}
    @GetMapping("/overview")
    public DashboardService.Overview overview(@AuthenticationPrincipal IdentityPrincipal user,
        @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required=false) UUID contestId){
        return service.overview(user.userId(),from,to,contestId);
    }
}
