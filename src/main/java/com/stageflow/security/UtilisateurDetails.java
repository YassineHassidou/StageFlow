package com.stageflow.security;

import com.stageflow.entity.Utilisateur;
import java.util.Collection;
import org.springframework.security.core.context.SecurityContextHolder;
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

    // Une adresse peut être réattribuée entre le filtre JWT et la relecture métier.
    public static boolean memeSession(Utilisateur relu) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return true; // appels internes sans requête HTTP
        return auth.getPrincipal() instanceof UtilisateurDetails details
                && relu.isActif() && relu.getId().equals(details.utilisateur.getId())
                && relu.getVersionJeton() == details.utilisateur.getVersionJeton();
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