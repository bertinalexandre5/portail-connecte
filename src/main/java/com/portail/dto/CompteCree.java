package com.portail.dto;

// Réponse à la création d'un compte : le mot de passe provisoire n'est montré qu'ici, une seule fois
public record CompteCree(CompteResume compte, String motDePasseProvisoire) {
}
