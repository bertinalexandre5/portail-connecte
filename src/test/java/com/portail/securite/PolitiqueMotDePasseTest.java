package com.portail.securite;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class PolitiqueMotDePasseTest {

    @Test
    void refuseUnMotDePasseAbsentOuTropCourt() {
        assertEquals("minimum 12 caractères", PolitiqueMotDePasse.motifDeRefus(null));
        assertEquals("minimum 12 caractères", PolitiqueMotDePasse.motifDeRefus("a".repeat(11)));
    }

    @Test
    void accepteDe12CaracteresA72Octets() {
        assertNull(PolitiqueMotDePasse.motifDeRefus("a".repeat(12)));
        assertNull(PolitiqueMotDePasse.motifDeRefus("a".repeat(72)));
    }

    @Test
    void refuseAuDela72Octets() {
        assertEquals("maximum 72 octets", PolitiqueMotDePasse.motifDeRefus("a".repeat(73)));
    }

    @Test
    void laLimiteSeCompteEnOctetsEtPasEnCaracteres() {
        // « é » occupe 2 octets en UTF-8 : 36 lettres font 72 octets, 37 en font 74
        assertNull(PolitiqueMotDePasse.motifDeRefus("é".repeat(36)));
        assertNotNull(PolitiqueMotDePasse.motifDeRefus("é".repeat(37)));
    }
}
