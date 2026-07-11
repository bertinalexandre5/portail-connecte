package com.portail.modele;

public class PorteSimulee implements PorteCommande{


    private EtatPorte etat;

    // Le constructeur : à la création, le portail est fermé.
    public PorteSimulee() {
        this.etat = EtatPorte.FERME;
    }

    @Override
    public void ouvrir() {
        // 1. On vérifie d'abord que l'action a du sens
        boolean dejaOuvert = (this.etat == EtatPorte.OUVERT);
        if (dejaOuvert) {
            System.out.println("Le portail est déjà ouvert.");
            return;
        }

        // 2. On passe dans l'état "en train de s'ouvrir"
        this.etat = EtatPorte.OUVERTURE_EN_COURS;
        System.out.println("Le portail s'ouvre...");

        // 3. On simule le temps que met le moteur
        attendreMoteur();

        // 4. Mouvement terminé : le portail est ouvert
        this.etat = EtatPorte.OUVERT;
        System.out.println("Le port-5ail est ouvert.");
    }

    @Override
    public void fermer() {
        // Même logique inversée
        boolean dejaFerme = (this.etat == EtatPorte.FERME);
        if (dejaFerme) {
            System.out.println("Le portail est déjà fermé.");
            return;
        }

        this.etat = EtatPorte.FERMETURE_EN_COURS;
        System.out.println("Le portail se ferme...");

        attendreMoteur();

        this.etat = EtatPorte.FERME;
        System.out.println("Le portail est fermé.");
    }

    @Override
    public EtatPorte lireEtat() {
        return this.etat;
    }

    // On imite le temps qui passe lors de la fermeture / ouverture du portail.
    private void attendreMoteur() {
        int dureeMouvementMs = 4000; // 3 secondes
        try {
            Thread.sleep(dureeMouvementMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
