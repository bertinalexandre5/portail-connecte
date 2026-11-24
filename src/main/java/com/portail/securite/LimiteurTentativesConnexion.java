package com.portail.securite;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Freine les essais de mots de passe : après ECHECS_MAX échecs, la clé (adresse IP + email) est bloquée
// pendant DUREE_BLOCAGE. Les compteurs sont en mémoire : ils repartent de zéro au redémarrage de l'appli.
@Component
public class LimiteurTentativesConnexion {

    static final int ECHECS_MAX = 5;
    static final Duration DUREE_BLOCAGE = Duration.ofMinutes(15);

    // Au-delà de ce nombre d'entrées, on supprime celles qui ne servent plus
    private static final int SEUIL_NETTOYAGE = 1000;

    // Échecs d'une série et instant du dernier : la série est oubliée DUREE_BLOCAGE après son dernier échec
    private record Suivi(int echecs, Instant dernierEchec) {
    }

    private final Clock horloge;
    private final Map<String, Suivi> suivis = new ConcurrentHashMap<>();

    public LimiteurTentativesConnexion(Clock horloge) {
        this.horloge = horloge;
    }

    public boolean estBloque(String cle) {
        Suivi suivi = suivis.get(cle);
        return suivi != null && suivi.echecs() >= ECHECS_MAX && !estPerime(suivi);
    }

    // Durée restante avant la fin du blocage (zéro si la clé n'est pas bloquée)
    public Duration tempsRestant(String cle) {
        Suivi suivi = suivis.get(cle);
        if (suivi == null) {
            return Duration.ZERO;
        }
        Duration restant = Duration.between(horloge.instant(), suivi.dernierEchec().plus(DUREE_BLOCAGE));
        return restant.isNegative() ? Duration.ZERO : restant;
    }

    public void enregistrerEchec(String cle) {
        Instant maintenant = horloge.instant();
        // merge est atomique : deux échecs simultanés sur la même clé ne s'écrasent pas
        suivis.merge(cle, new Suivi(1, maintenant),
                (ancien, nouveau) -> estPerime(ancien) ? nouveau : new Suivi(ancien.echecs() + 1, maintenant));

        if (suivis.size() > SEUIL_NETTOYAGE) {
            suivis.values().removeIf(this::estPerime);
        }
    }

    // Une connexion réussie efface l'historique d'échecs de cette clé
    public void reinitialiser(String cle) {
        suivis.remove(cle);
    }

    int taille() {
        return suivis.size();
    }

    private boolean estPerime(Suivi suivi) {
        return !horloge.instant().isBefore(suivi.dernierEchec().plus(DUREE_BLOCAGE));
    }
}
