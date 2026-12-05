package com.stageflow.security;

import com.stageflow.entity.Utilisateur;
import java.util.Collection;
import java.util.List;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

@Getter
public class UtilisateurDetails implements UserDetails {
    private final Utilisateur utilisateur;

    public UtilisateurDetails(Utilisateur utilisateur) {
        this.utilisateur = utilisateur;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + utilisateur.getRole().name()));
    }

    @Override
    public String getPassword() { return utilisateur.getMotDePasse(); }

    @Override
    public String getUsername() { return utilisateur.getEmail(); }

    @Override
    public boolean isEnabled() { return utilisateur.isActif(); }
}