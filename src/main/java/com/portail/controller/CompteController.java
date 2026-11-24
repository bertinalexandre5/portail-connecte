package com.portail.controller;

import com.portail.dto.ProfilUtilisateur;
import com.portail.modele.Utilisateur;
import com.portail.securite.DemandeChangementMotDePasse;
import com.portail.securite.JwtService;
import com.portail.service.UtilisateurService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

// Routes de l'utilisateur connecté, quel que soit son rôle
@RestController
@RequestMapping("/compte")
public class CompteController {

    private final UtilisateurService utilisateurService;
    private final JwtService jwtService;

    public CompteController(UtilisateurService utilisateurService, JwtService jwtService) {
        this.utilisateurService = utilisateurService;
        this.jwtService = jwtService;
    }

    // Pseudo, rôle et obligation de changer de mot de passe : de quoi construire l'écran
    @GetMapping("/moi")
    public ProfilUtilisateur moi(Principal utilisateurConnecte) {
        return utilisateurService.profil(utilisateurConnecte.getName());
    }

    @PutMapping("/mot-de-passe")
    public ResponseEntity<?> changerMotDePasse(@RequestBody DemandeChangementMotDePasse demande,
                                               Principal utilisateurConnecte) {
        try {
            // L'identité vient du jeton, jamais du corps de la requête : on ne modifie que son propre compte
            Utilisateur utilisateur = utilisateurService.changerMotDePasse(
                    utilisateurConnecte.getName(),
                    demande.getAncienMotDePasse(),
                    demande.getNouveauMotDePasse());
            // Les anciens jetons sont devenus invalides, y compris celui de cet appareil : on en renvoie un neuf
            return ResponseEntity.ok(jwtService.genererToken(utilisateur));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
}
