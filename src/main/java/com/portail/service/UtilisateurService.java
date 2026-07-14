package com.portail.service;

import com.portail.modele.Utilisateur;
import com.portail.repository.UtilisateurRepository;
import com.portail.securite.DemandeCreationCompte;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class UtilisateurService {

    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;

    public UtilisateurService(UtilisateurRepository utilisateurRepository,
                              PasswordEncoder passwordEncoder) {
        this.utilisateurRepository = utilisateurRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public Utilisateur creerCompte(DemandeCreationCompte demande) {
        // Refuse si l'email est déjà pris
        if (utilisateurRepository.findByEmail(demande.getEmail()).isPresent()) {
            throw new IllegalArgumentException("Cet email est déjà utilisé");
        }

        String motDePasseHache = passwordEncoder.encode(demande.getMotDePasse());

        Utilisateur nouveau = new Utilisateur(
                demande.getEmail(),
                demande.getPseudo(),
                motDePasseHache,
                demande.getRole()
        );

        return utilisateurRepository.save(nouveau);
    }

    public List<Utilisateur> listerComptes() {
        return utilisateurRepository.findAll();
    }

    public void changerActivation(Long id, boolean actif) {
        Utilisateur utilisateur = utilisateurRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Compte introuvable"));
        utilisateur.setActif(actif);
        utilisateurRepository.save(utilisateur);
    }

    public void supprimerCompte(Long id) {
        utilisateurRepository.deleteById(id);
    }
}