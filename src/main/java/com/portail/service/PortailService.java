package com.portail.service;


import com.portail.modele.EtatPorte;
import com.portail.modele.EvenementPortail;
import com.portail.modele.PorteCommande;
import com.portail.repository.EvenementRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class PortailService {

    private final PorteCommande porte;
    private final EvenementRepository evenementRepository;


    public PortailService(PorteCommande porte, EvenementRepository evenementRepository) {
        this.porte = porte;
        this.evenementRepository = evenementRepository;
    }

    public EtatPorte ouvrirPortail() {
        this.porte.ouvrir();
        enregistrerEvenement("OUVERTURE");
        return this.porte.lireEtat();
    }

    public EtatPorte fermerPortail() {
        this.porte.fermer();
        enregistrerEvenement("FERMETURE");
        return this.porte.lireEtat();
    }

    public EtatPorte consulterEtat() {
        return this.porte.lireEtat();
    }

    private void enregistrerEvenement(String typeAction) {
        LocalDateTime maintenant = LocalDateTime.now();
        EvenementPortail evenement = new EvenementPortail(typeAction, maintenant);
        this.evenementRepository.save(evenement);
    }

    public List<EvenementPortail> consulterHistorique() {
        return this.evenementRepository.findAll();
    }
}
