package com.portail.securite;

import java.time.LocalDate;

// Ce que l'administrateur envoie pour créer un compte. Le rôle et le mot de passe n'en font pas partie :
// le compte est toujours « utilisateur » et son mot de passe provisoire est fabriqué par le serveur.
// valableJusquAu (facultatif) : dernier jour où le compte peut se connecter, par exemple pour un invité.
public record DemandeCreationCompte(String email, String pseudo, LocalDate valableJusquAu) {
}
