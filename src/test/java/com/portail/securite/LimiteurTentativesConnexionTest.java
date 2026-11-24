package com.portail.securite;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LimiteurTentativesConnexionTest {

    private static final String CLE = "192.0.2.10|marie@example.org";

    private HorlogeMutable horloge;
    private LimiteurTentativesConnexion limiteur;

    // Horloge dont on fait avancer l'heure à la main, pour tester sans attendre
    private static class HorlogeMutable extends Clock {
        private Instant instant;

        HorlogeMutable(Instant depart) {
            this.instant = depart;
        }

        void avancer(Duration duree) {
            instant = instant.plus(duree);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }

    @BeforeEach
    void preparer() {
        horloge = new HorlogeMutable(Instant.parse("2026-11-24T10:00:00Z"));
        limiteur = new LimiteurTentativesConnexion(horloge);
    }

    private void echouer(String cle, int fois) {
        for (int i = 0; i < fois; i++) {
            limiteur.enregistrerEchec(cle);
        }
    }

    @Test
    void neBloquePasAvantLeCinquiemeEchec() {
        echouer(CLE, 4);

        assertFalse(limiteur.estBloque(CLE));
    }

    @Test
    void bloqueAuCinquiemeEchec() {
        echouer(CLE, 5);

        assertTrue(limiteur.estBloque(CLE));
    }

    @Test
    void resteBloqueJusquAuxQuinzeMinutes() {
        echouer(CLE, 5);

        horloge.avancer(Duration.ofMinutes(14).plusSeconds(59));

        assertTrue(limiteur.estBloque(CLE));
    }

    @Test
    void debloqueApresQuinzeMinutes() {
        echouer(CLE, 5);

        horloge.avancer(Duration.ofMinutes(15));

        assertFalse(limiteur.estBloque(CLE));
    }

    @Test
    void uneConnexionReussieRemetLeCompteurAZero() {
        echouer(CLE, 4);

        limiteur.reinitialiser(CLE);
        echouer(CLE, 4);

        assertFalse(limiteur.estBloque(CLE));
    }

    @Test
    void deuxCouplesDifferentsSontIndependants() {
        echouer(CLE, 5);

        assertFalse(limiteur.estBloque("192.0.2.10|paul@example.org"));
        assertFalse(limiteur.estBloque("198.51.100.7|marie@example.org"));
    }

    @Test
    void uneSerieAbandonneeRepartDeZero() {
        echouer(CLE, 4);
        horloge.avancer(Duration.ofMinutes(16));

        echouer(CLE, 4);
        assertFalse(limiteur.estBloque(CLE));

        echouer(CLE, 1);
        assertTrue(limiteur.estBloque(CLE));
    }

    @Test
    void indiqueLeTempsRestantAvantLeDeblocage() {
        echouer(CLE, 5);
        assertEquals(Duration.ofMinutes(15), limiteur.tempsRestant(CLE));

        horloge.avancer(Duration.ofMinutes(5));
        assertEquals(Duration.ofMinutes(10), limiteur.tempsRestant(CLE));

        horloge.avancer(Duration.ofMinutes(20));
        assertEquals(Duration.ZERO, limiteur.tempsRestant(CLE));
    }

    @Test
    void supprimeLesEntreesPerimeesQuandElleSontTropNombreuses() {
        for (int i = 0; i < 1001; i++) {
            limiteur.enregistrerEchec("192.0.2.1|compte" + i + "@example.org");
        }
        horloge.avancer(Duration.ofMinutes(16));

        limiteur.enregistrerEchec(CLE);

        assertEquals(1, limiteur.taille());
    }
}
