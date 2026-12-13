package br.com.aprovatrack.identity.infrastructure.security;

import br.com.aprovatrack.identity.infrastructure.persistence.UserAccountEntity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public record IdentityPrincipal(UserAccountEntity account) implements UserDetails {
    @Override public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_USER"));
    }
    @Override public String getPassword() { return account.getPasswordHash(); }
    @Override public String getUsername() { return account.getEmail(); }
    @Override public boolean isEnabled() { return account.isEnabled(); }
    @Override public boolean isAccountNonExpired() { return true; }
    @Override public boolean isAccountNonLocked() { return true; }
    @Override public boolean isCredentialsNonExpired() { return true; }
    public UUID userId() { return account.getId(); }
    public String displayName() { return account.getDisplayName(); }
}