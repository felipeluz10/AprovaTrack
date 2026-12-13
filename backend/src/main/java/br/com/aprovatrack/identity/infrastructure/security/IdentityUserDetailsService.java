package br.com.aprovatrack.identity.infrastructure.security;

import br.com.aprovatrack.identity.infrastructure.persistence.UserAccountRepository;
import org.springframework.security.core.userdetails.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IdentityUserDetailsService implements UserDetailsService {
    private final UserAccountRepository users;
    public IdentityUserDetailsService(UserAccountRepository users) { this.users=users; }
    @Override @Transactional(readOnly=true)
    public UserDetails loadUserByUsername(String username) {
        return users.findByEmailIgnoreCase(username.trim())
                .map(IdentityPrincipal::new)
                .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
    }
}