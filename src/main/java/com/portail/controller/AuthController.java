package com.portail.controller;

import com.portail.modele.Utilisateur;
import com.portail.repository.UtilisateurRepository;
import com.portail.securite.DemandeConnexion;
import com.portail.securite.JwtService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthController(UtilisateurRepository utilisateurRepository,
                          PasswordEncoder passwordEncoder,
                          JwtService jwtService) {
        this.utilisateurRepository = utilisateurRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody DemandeConnexion demande) {
        Optional<Utilisateur> resultat = utilisateurRepository.findByEmail(demande.getEmail());

        // L'email n'existe pas : on refuse
        if (resultat.isEmpty()) {
            return ResponseEntity.status(401).body("Identifiants invalides");
        }

        Utilisateur utilisateur = resultat.get();

        // Compte désactivé : accès refusé
        if (!utilisateur.isActif()) {
            return ResponseEntity.status(403).body("Compte désactivé");
        }

        // Le mot de passe fourni ne correspond pas à l'empreinte stockée
        boolean motDePasseValide = passwordEncoder.matches(
                demande.getMotDePasse(),
                utilisateur.getMotDePasse()
        );
        if (!motDePasseValide) {
            return ResponseEntity.status(401).body("Identifiants invalides");
        }

        // Tout est bon : on fabrique et renvoie le jeton
        String token = jwtService.genererToken(utilisateur);
        return ResponseEntity.ok(token);
    }
}