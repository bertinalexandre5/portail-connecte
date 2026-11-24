package com.portail.controller;


import com.portail.dto.EvenementHistorique;
import com.portail.modele.EtatPorte;
import com.portail.service.PortailService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/portail")
public class PortailController {

    private final PortailService service;

    public PortailController(PortailService service) {
        this.service = service;
    }

    @PostMapping("/ouvrir")   // POST /portail/ouvrir
    public EtatPorte ouvrir(Principal utilisateurConnecte) {
        return this.service.ouvrirPortail(utilisateurConnecte.getName());
    }

    @PostMapping("/fermer")   // POST /portail/fermer
    public EtatPorte fermer(Principal utilisateurConnecte) {
        return this.service.fermerPortail(utilisateurConnecte.getName());
    }

    @GetMapping("/etat")      // GET /portail/etat
    public EtatPorte etat() {
        return this.service.consulterEtat();
    }

    // Les 50 derniers événements, du plus récent au plus ancien (réservé aux administrateurs)
    @GetMapping("/historique")
    public List<EvenementHistorique> historique() {
        return this.service.consulterHistorique();
    }
}
