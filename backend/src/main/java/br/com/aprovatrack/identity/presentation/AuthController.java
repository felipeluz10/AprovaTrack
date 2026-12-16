package br.com.aprovatrack.identity.presentation;

import br.com.aprovatrack.identity.application.IdentityService;
import br.com.aprovatrack.identity.infrastructure.security.IdentityPrincipal;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.security.authentication.*;
import org.springframework.security.core.*;
import org.springframework.security.core.context.*;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final IdentityService identities;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository contextRepository;

    public AuthController(IdentityService identities, AuthenticationManager authenticationManager,
            SecurityContextRepository contextRepository) {
        this.identities=identities; this.authenticationManager=authenticationManager;
        this.contextRepository=contextRepository;
    }

    public record BootstrapRequest(@NotBlank @Size(max=512) String token,
            @NotBlank @Email @Size(max=320) String email,
            @NotBlank @Size(max=120) String displayName,
            @NotBlank @Size(min=12,max=128) String password) {}
    public record LoginRequest(@NotBlank @Email @Size(max=320) String email,
            @NotBlank @Size(max=128) String password) {}
    public record UserResponse(UUID id, String email, String displayName) {}
    public record CsrfResponse(String token) {}
    public record BootstrapStatus(boolean available) {}

    @GetMapping("/bootstrap/status")
    public BootstrapStatus bootstrapStatus() {
        return new BootstrapStatus(identities.bootstrapAvailable());
    }

    @GetMapping("/csrf")
    public CsrfResponse csrf(CsrfToken token) { return new CsrfResponse(token.getToken()); }

    @PostMapping("/bootstrap")
    public ResponseEntity<UserResponse> bootstrap(@Valid @RequestBody BootstrapRequest body) {
        var user=identities.bootstrap(body.token(), body.email(), body.displayName(), body.password());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new UserResponse(user.getId(), user.getEmail(), user.getDisplayName()));
    }

    @PostMapping("/login")
    public UserResponse login(@Valid @RequestBody LoginRequest body,
            HttpServletRequest request, HttpServletResponse response) {
        Authentication authentication;
        try {
            authentication=authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
                    body.email().trim().toLowerCase(), body.password()));
        } catch (AuthenticationException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        if (request.getSession(false)!=null) request.changeSessionId();
        SecurityContext context=SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        contextRepository.saveContext(context, request, response);
        IdentityPrincipal user=(IdentityPrincipal)authentication.getPrincipal();
        return new UserResponse(user.userId(), user.getUsername(), user.displayName());
    }

    @GetMapping("/me")
    public UserResponse me(Authentication authentication) {
        IdentityPrincipal user=(IdentityPrincipal)authentication.getPrincipal();
        return new UserResponse(user.userId(), user.getUsername(), user.displayName());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        SecurityContextHolder.clearContext();
        contextRepository.saveContext(SecurityContextHolder.createEmptyContext(), request, response);
        HttpSession session=request.getSession(false);
        if (session!=null) session.invalidate();
        return ResponseEntity.noContent().build();
    }
}