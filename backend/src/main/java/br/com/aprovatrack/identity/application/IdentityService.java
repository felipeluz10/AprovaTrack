package br.com.aprovatrack.identity.application;

import br.com.aprovatrack.identity.infrastructure.persistence.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Service
public class IdentityService {
    private final UserAccountRepository users;
    private final PasswordEncoder encoder;
    private final String bootstrapToken;
    public IdentityService(UserAccountRepository users, PasswordEncoder encoder,
            @Value("${app.security.bootstrap-token:}") String bootstrapToken) {
        this.users=users; this.encoder=encoder; this.bootstrapToken=bootstrapToken;
    }
    @Transactional(readOnly = true)
    public boolean bootstrapAvailable() {
        return !bootstrapToken.isBlank() && users.count() == 0;
    }

    @Transactional
    public UserAccountEntity bootstrap(String token, String email, String displayName, String password) {
        if (bootstrapToken.isBlank() || token==null || !MessageDigest.isEqual(
                bootstrapToken.getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8))) {
            throw new AccessDeniedException("Invalid bootstrap token");
        }
        users.lockBootstrap();
        if (users.count()>0) throw new ResponseStatusException(HttpStatus.CONFLICT, "Initial account already created");
        return users.saveAndFlush(UserAccountEntity.create(
                email.trim().toLowerCase(), displayName.trim(), encoder.encode(password)));
    }
}