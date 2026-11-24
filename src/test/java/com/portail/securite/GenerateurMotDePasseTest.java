package com.portail.securite;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GenerateurMotDePasseTest {

    // Quatre groupes de 4 caractères séparés par des tirets, sans 0 O 1 l I
    private static final String FORMAT = "^[A-HJ-NP-Za-km-np-z2-9]{4}(-[A-HJ-NP-Za-km-np-z2-9]{4}){3}$";

    private final GenerateurMotDePasse generateur = new GenerateurMotDePasse();

    @Test
    void respecteLeFormatEtLaPolitiqueDeMotDePasse() {
        for (int i = 0; i < 500; i++) {
            String motDePasse = generateur.generer();

            assertTrue(motDePasse.matches(FORMAT), motDePasse);
            assertEquals(19, motDePasse.length());
            assertNull(PolitiqueMotDePasse.motifDeRefus(motDePasse));
        }
    }

    @Test
    void neRepeteJamaisLeMemeMotDePasse() {
        Set<String> obtenus = new HashSet<>();
        for (int i = 0; i < 2000; i++) {
            obtenus.add(generateur.generer());
        }

        assertEquals(2000, obtenus.size());
    }
}
