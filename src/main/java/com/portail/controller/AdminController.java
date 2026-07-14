package com.portail.controller;

import com.portail.modele.Utilisateur;
import com.portail.securite.DemandeCreationCompte;
import com.portail.service.UtilisateurService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/admin/utilisateurs")
public class AdminController {

    private final UtilisateurService utilisateurService;

    public AdminController(UtilisateurService utilisateurService) {
        this.utilisateurService = utilisateurService;
    }

    @PostMapping
    public ResponseEntity<?> creer(@RequestBody DemandeCreationCompte demande) {
        try {
            Utilisateur cree = utilisateurService.creerCompte(demande);
            return ResponseEntity.ok(cree);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @GetMapping
    public List<Utilisateur> lister() {
        return utilisateurService.listerComptes();
    }

    @PutMapping("/{id}/activation")
    public ResponseEntity<?> changerActivation(@PathVariable Long id,
                                               @RequestBody boolean actif) {
        utilisateurService.changerActivation(id, actif);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> supprimer(@PathVariable Long id) {
        utilisateurService.supprimerCompte(id);
        return ResponseEntity.ok().build();
    }
}