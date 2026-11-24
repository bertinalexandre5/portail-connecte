package com.portail.service;


import com.portail.dto.EvenementHistorique;
import com.portail.modele.EtatPorte;
import com.portail.modele.EvenementPortail;
import com.portail.modele.PorteCommande;
import com.portail.modele.Utilisateur;
import com.portail.repository.EvenementRepository;
import com.portail.repository.UtilisateurRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.List;

@Service
public class PortailService {

    private final PorteCommande porte;
    private final EvenementRepository evenementRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final Clock horloge;

    public PortailService(PorteCommande porte,
                          EvenementRepository evenementRepository,
                          UtilisateurRepository utilisateurRepository,
                          Clock horloge) {
        this.porte = porte;
        this.evenementRepository = evenementRepository;
        this.utilisateurRepository = utilisateurRepository;
        this.horloge = horloge;
    }

    public EtatPorte ouvrirPortail(String emailUtilisateur) {
        this.porte.ouvrir();
        enregistrerEvenement("OUVERTURE", emailUtilisateur);
        return this.porte.lireEtat();
    }

    public EtatPorte fermerPortail(String emailUtilisateur) {
        this.porte.fermer();
        enregistrerEvenement("FERMETURE", emailUtilisateur);
        return this.porte.lireEtat();
    }

    public EtatPorte consulterEtat() {
        return this.porte.lireEtat();
    }

    public List<EvenementHistorique> consulterHistorique() {
        return this.evenementRepository.findTop50ByOrderByDateHeureDescIdDesc().stream()
                .map(evenement -> new EvenementHistorique(
                        evenement.getTypeAction(), evenement.getDateHeure(), evenement.getAuteur()))
                .toList();
    }

    private void enregistrerEvenement(String typeAction, String emailUtilisateur) {
        // Le pseudo est recopié dans l'événement ; à défaut (compte introuvable), on garde l'email
        String auteur = this.utilisateurRepository.findByEmail(emailUtilisateur)
                .map(Utilisateur::getPseudo)
                .orElse(emailUtilisateur);

        this.evenementRepository.save(new EvenementPortail(typeAction, horloge.instant(), auteur));
    }
}
