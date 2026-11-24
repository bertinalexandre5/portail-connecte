package com.portail.securite;

import java.util.Locale;

// Une même adresse peut être saisie de plusieurs façons (« Marie@Exemple.org », espace en trop...) :
// on la ramène à une forme unique avant toute recherche ou enregistrement.
public final class AdresseEmail {

    private AdresseEmail() {
    }

    public static String normaliser(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
