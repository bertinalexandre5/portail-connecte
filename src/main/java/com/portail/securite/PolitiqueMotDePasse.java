package com.portail.securite;

import java.nio.charset.StandardCharsets;

// Règles communes à tous les endroits où un mot de passe est choisi ou fourni
public final class PolitiqueMotDePasse {

    public static final int LONGUEUR_MIN = 12;

    // BCrypt ignore tout ce qui dépasse 72 octets : on refuse plutôt que de tronquer en silence
    public static final int OCTETS_MAX = 72;

    private PolitiqueMotDePasse() {
    }

    // Renvoie la raison du refus, ou null si le mot de passe respecte les règles
    public static String motifDeRefus(String motDePasse) {
        if (motDePasse == null || motDePasse.length() < LONGUEUR_MIN) {
            return "minimum " + LONGUEUR_MIN + " caractères";
        }
        if (depasseLaLimiteBcrypt(motDePasse)) {
            return "maximum " + OCTETS_MAX + " octets";
        }
        return null;
    }

    // La limite se compte en octets, pas en caractères : un « é » en occupe 2 en UTF-8
    public static boolean depasseLaLimiteBcrypt(String motDePasse) {
        return motDePasse.getBytes(StandardCharsets.UTF_8).length > OCTETS_MAX;
    }
}
