package com.portail.controller;


import com.portail.modele.EtatPorte;
import com.portail.service.PortailService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/portail")
public class PortailController {

    private final PortailService service;

    public PortailController(PortailService service) {
        this.service = service;
    }

    @PostMapping("/ouvrir")   // POST /portail/ouvrir
    public EtatPorte ouvrir() {
        return this.service.ouvrirPortail();
    }

    @PostMapping("/fermer")   // POST /portail/fermer
    public EtatPorte fermer() {
        return this.service.fermerPortail();
    }

    @GetMapping("/etat")      // GET /portail/etat
    public EtatPorte etat() {
        return this.service.consulterEtat();
    }
}
