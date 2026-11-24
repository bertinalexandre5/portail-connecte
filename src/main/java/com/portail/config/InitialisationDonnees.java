package com.portail.config;

import com.portail.modele.Role;
import com.portail.modele.Utilisateur;
import com.portail.repository.UtilisateurRepository;
import com.portail.securite.AdresseEmail;
import com.portail.securite.PolitiqueMotDePasse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class InitialisationDonnees implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(InitialisationDonnees.class);

    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminMotDePasse;

    public InitialisationDonnees(UtilisateurRepository utilisateurRepository,
                                 PasswordEncoder passwordEncoder,
                                 @Value("${admin.email}") String adminEmail,
                                 @Value("${admin.password}") String adminMotDePasse) {
        this.utilisateurRepository = utilisateurRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminMotDePasse = adminMotDePasse;
    }

    @Override
    public void run(String... args) {
        // L'admin n'est créé qu'au premier démarrage : ensuite, la base fait foi
        if (utilisateurRepository.count() > 0) {
            return;
        }

        // Pas de valeur par défaut : sans identifiants fournis, mieux vaut aucun compte qu'un compte connu
        if (adminEmail.isBlank() || adminMotDePasse.isBlank()) {
            log.warn("Base vide mais ADMIN_EMAIL / ADMIN_PASSWORD non définies : aucun compte administrateur créé.");
            return;
        }

        String motifRefus = PolitiqueMotDePasse.motifDeRefus(adminMotDePasse);
        if (motifRefus != null) {
            log.error("ADMIN_PASSWORD refusé ({}) : aucun compte administrateur créé.", motifRefus);
            return;
        }

        Utilisateur admin = new Utilisateur(
                AdresseEmail.normaliser(adminEmail),
                "Admin",
                passwordEncoder.encode(adminMotDePasse),
                Role.ADMIN
        );
        utilisateurRepository.save(admin);

        // Le mot de passe ne doit jamais apparaître dans les logs
        log.info("Compte administrateur initial créé pour {}.", admin.getEmail());
    }
}
