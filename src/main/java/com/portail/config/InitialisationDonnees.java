package com.portail.config;

import com.portail.modele.Role;
import com.portail.modele.Utilisateur;
import com.portail.repository.UtilisateurRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class InitialisationDonnees implements CommandLineRunner {

    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;

    public InitialisationDonnees(UtilisateurRepository utilisateurRepository,
                                 PasswordEncoder passwordEncoder) {
        this.utilisateurRepository = utilisateurRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        // On ne crée le compte par défaut que si la base est vide
        if (utilisateurRepository.count() == 0) {
            String motDePasseHache = passwordEncoder.encode("changeMoi123");

            Utilisateur admin = new Utilisateur(
                    "admin@portail.local",
                    "Admin",
                    motDePasseHache,
                    Role.ADMIN
            );

            utilisateurRepository.save(admin);
            System.out.println(">>> Compte admin par défaut créé : admin@portail.local / changeMoi123");
        }
    }
}