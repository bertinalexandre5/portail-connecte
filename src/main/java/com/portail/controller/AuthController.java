package com.portail.controller;

import com.portail.modele.Utilisateur;
import com.portail.repository.UtilisateurRepository;
import com.portail.securite.AdresseEmail;
import com.portail.securite.DemandeConnexion;
import com.portail.securite.JwtService;
import com.portail.securite.LimiteurTentativesConnexion;
import com.portail.securite.PolitiqueMotDePasse;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    // Même message pour tous les refus : on ne révèle ni qu'un compte existe, ni qu'il est désactivé
    private static final String MESSAGE_ECHEC = "Identifiants invalides";
    private static final String MESSAGE_BLOCAGE = "Trop de tentatives. Réessayez dans quelques minutes.";

    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LimiteurTentativesConnexion limiteur;
    private final Clock horloge;

    // Empreinte d'un mot de passe aléatoire : quand l'email est inconnu, on la compare quand même au mot de passe
    // fourni pour que la réponse prenne autant de temps que pour un vrai compte
    private final String empreinteFictive;

    public AuthController(UtilisateurRepository utilisateurRepository,
                          PasswordEncoder passwordEncoder,
                          JwtService jwtService,
                          LimiteurTentativesConnexion limiteur,
                          Clock horloge) {
        this.utilisateurRepository = utilisateurRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.limiteur = limiteur;
        this.horloge = horloge;
        this.empreinteFictive = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody DemandeConnexion demande, HttpServletRequest requete) {
        String email = AdresseEmail.normaliser(demande.getEmail());
        String adresseIp = requete.getRemoteAddr();
        String cle = adresseIp + "|" + email;

        // Couple déjà bloqué : on refuse sans même regarder le mot de passe, sinon le blocage ne servirait à rien
        if (limiteur.estBloque(cle)) {
            long secondes = limiteur.tempsRestant(cle).toSeconds() + 1;
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .header(HttpHeaders.RETRY_AFTER, String.valueOf(secondes))
                    .body(MESSAGE_BLOCAGE);
        }

        Optional<Utilisateur> resultat = utilisateurRepository.findByEmail(email);

        if (!identifiantsValides(demande.getMotDePasse(), resultat)) {
            limiteur.enregistrerEchec(cle);
            log.warn("Échec de connexion pour {} depuis {}", assainir(email), adresseIp);
            if (limiteur.estBloque(cle)) {
                log.warn("Connexion bloquée pour {} depuis {}", assainir(email), adresseIp);
            }
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(MESSAGE_ECHEC);
        }

        limiteur.reinitialiser(cle);
        return ResponseEntity.ok(jwtService.genererToken(resultat.get()));
    }

    private boolean identifiantsValides(String motDePasse, Optional<Utilisateur> resultat) {
        // BCrypt ne lit que les 72 premiers octets : au-delà, le mot de passe ne peut pas être valide
        if (motDePasse == null || PolitiqueMotDePasse.depasseLaLimiteBcrypt(motDePasse)) {
            return false;
        }

        String empreinte = resultat.map(Utilisateur::getMotDePasse).orElse(empreinteFictive);
        boolean correspond = passwordEncoder.matches(motDePasse, empreinte);

        // L'état du compte (actif, non expiré) n'est regardé qu'après le mot de passe, pour que les refus se ressemblent
        return resultat.isPresent() && resultat.get().estUtilisable(horloge.instant()) && correspond;
    }

    // Une valeur saisie par le client ne doit pas pouvoir fabriquer de fausses lignes dans les logs
    private static String assainir(String valeur) {
        String sansControle = valeur.replaceAll("\\p{Cntrl}", "_");
        return sansControle.length() > 100 ? sansControle.substring(0, 100) : sansControle;
    }
}
