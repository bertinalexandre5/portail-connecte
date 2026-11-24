package com.portail.controller;

import com.portail.dto.CompteResume;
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

import java.security.Principal;
import java.util.List;

// Gestion des comptes : toutes ces routes sont réservées aux administrateurs (voir SecurityConfig)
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
            return ResponseEntity.ok(utilisateurService.creerCompte(demande));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @GetMapping
    public List<CompteResume> lister() {
        return utilisateurService.listerComptes();
    }

    // L'administrateur connecté est transmis pour que le service l'empêche d'agir sur son propre compte
    @PutMapping("/{id}/activation")
    public ResponseEntity<?> changerActivation(@PathVariable Long id,
                                               @RequestBody boolean actif,
                                               Principal administrateur) {
        try {
            utilisateurService.changerActivation(id, actif, administrateur.getName());
            return ResponseEntity.ok().build();
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PostMapping("/{id}/mot-de-passe")
    public ResponseEntity<?> reinitialiserMotDePasse(@PathVariable Long id, Principal administrateur) {
        try {
            return ResponseEntity.ok(utilisateurService.reinitialiserMotDePasse(id, administrateur.getName()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> supprimer(@PathVariable Long id, Principal administrateur) {
        try {
            utilisateurService.supprimerCompte(id, administrateur.getName());
            return ResponseEntity.ok().build();
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
}
