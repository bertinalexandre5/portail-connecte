package com.portail.service;


import com.portail.modele.EtatPorte;
import com.portail.modele.PorteCommande;
import org.springframework.stereotype.Service;

@Service
public class PortailService {

    private final PorteCommande porte;

    public PortailService(PorteCommande porte) {
        this.porte = porte;
    }

    public EtatPorte ouvrirPortail() {
        this.porte.ouvrir();
        return this.porte.lireEtat();
    }

    public EtatPorte fermerPortail() {
        this.porte.fermer();
        return this.porte.lireEtat();
    }

    public EtatPorte consulterEtat() {
        return this.porte.lireEtat();
    }
}
