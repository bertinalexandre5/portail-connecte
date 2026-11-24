package com.portail.securite;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;

// Fabrique les mots de passe provisoires donnés aux nouveaux comptes
@Component
public class GenerateurMotDePasse {

    // Sans caractères ambigus (0 et O, 1 et l et I) : le mot de passe est souvent dicté ou recopié à la main
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";

    private static final int GROUPES = 4;
    private static final int CARACTERES_PAR_GROUPE = 4;

    // SecureRandom est conçu pour la cryptographie, contrairement à Random qui est prévisible
    private final SecureRandom hasard = new SecureRandom();

    // Exemple : « Xk7m-Rt9p-Qw3n-Zb4c » (16 caractères tirés au hasard, environ 93 bits d'entropie)
    public String generer() {
        StringBuilder motDePasse = new StringBuilder();
        for (int groupe = 0; groupe < GROUPES; groupe++) {
            if (groupe > 0) {
                motDePasse.append('-');
            }
            for (int i = 0; i < CARACTERES_PAR_GROUPE; i++) {
                motDePasse.append(ALPHABET.charAt(hasard.nextInt(ALPHABET.length())));
            }
        }
        return motDePasse.toString();
    }
}
