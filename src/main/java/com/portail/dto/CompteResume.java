package com.portail.dto;

import com.portail.modele.Role;
import com.portail.modele.Utilisateur;

import java.time.Instant;

// Ce que l'API montre d'un compte : jamais le mot de passe, même haché
public record CompteResume(Long id,
                           String email,
                           String pseudo,
                           Role role,
                           boolean actif,
                           boolean expire,
                           Instant expireLe,
                           Instant creeLe) {

    public static CompteResume de(Utilisateur utilisateur, Instant maintenant) {
        boolean expire = utilisateur.getExpireLe() != null && !maintenant.isBefore(utilisateur.getExpireLe());
        return new CompteResume(
                utilisateur.getId(),
                utilisateur.getEmail(),
                utilisateur.getPseudo(),
                utilisateur.getRole(),
                utilisateur.isActif(),
                expire,
                utilisateur.getExpireLe(),
                utilisateur.getCreeLe());
    }
}
