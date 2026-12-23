package br.com.aprovatrack.identity.presentation;

import br.com.aprovatrack.identity.application.AccountExportService;
import br.com.aprovatrack.identity.infrastructure.security.IdentityPrincipal;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Map;

@RestController
public class AccountExportController {
    private final AccountExportService service;

    public AccountExportController(AccountExportService service) {
        this.service = service;
    }

    @GetMapping(value = "/api/account/export", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> export(@AuthenticationPrincipal IdentityPrincipal user) {
        String date = LocalDate.now(ZoneOffset.UTC).format(DateTimeFormatter.BASIC_ISO_DATE);
        String filename = "aprovatack-export-" + date + ".json";
        return ResponseEntity.ok()
            .contentType(MediaType.APPLICATION_JSON)
            .header(HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment().filename(filename).build().toString())
            .body(service.export(user.userId()));
    }
}
