package com.portail.service;

import com.portail.dto.CompteCree;
import com.portail.dto.CompteResume;
import com.portail.dto.NouveauMotDePasse;
import com.portail.dto.ProfilUtilisateur;
import com.portail.modele.Role;
import com.portail.modele.Utilisateur;
import com.portail.repository.UtilisateurRepository;
import com.portail.securite.AdresseEmail;
import com.portail.securite.DemandeCreationCompte;
import com.portail.securite.GenerateurMotDePasse;
import com.portail.securite.PolitiqueMotDePasse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class UtilisateurService {

    // Une date de fin de validité s'entend en heure française : le compte reste utilisable jusqu'à minuit
    private static final ZoneId FUSEAU = ZoneId.of("Europe/Paris");

    // Volontairement simple : quelque chose, un @, quelque chose, un point, quelque chose
    private static final Pattern FORMAT_EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final int LONGUEUR_MAX_EMAIL = 254;
    private static final int LONGUEUR_MAX_PSEUDO = 40;

    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;
    private final GenerateurMotDePasse generateurMotDePasse;
    private final Clock horloge;

    public UtilisateurService(UtilisateurRepository utilisateurRepository,
                              PasswordEncoder passwordEncoder,
                              GenerateurMotDePasse generateurMotDePasse,
                              Clock horloge) {
        this.utilisateurRepository = utilisateurRepository;
        this.passwordEncoder = passwordEncoder;
        this.generateurMotDePasse = generateurMotDePasse;
        this.horloge = horloge;
    }

    public CompteCree creerCompte(DemandeCreationCompte demande) {
        String email = AdresseEmail.normaliser(demande.email());
        if (email.isEmpty()) {
            throw new IllegalArgumentException("Email requis");
        }
        if (email.length() > LONGUEUR_MAX_EMAIL || !FORMAT_EMAIL.matcher(email).matches()) {
            throw new IllegalArgumentException("Email invalide");
        }

        String pseudo = demande.pseudo() == null ? "" : demande.pseudo().trim();
        if (pseudo.isEmpty()) {
            throw new IllegalArgumentException("Pseudo requis");
        }
        if (pseudo.length() > LONGUEUR_MAX_PSEUDO) {
            throw new IllegalArgumentException("Pseudo trop long (" + LONGUEUR_MAX_PSEUDO + " caractères maximum)");
        }
        if (pseudo.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Pseudo invalide");
        }

        Instant expireLe = null;
        if (demande.valableJusquAu() != null) {
            if (demande.valableJusquAu().isBefore(LocalDate.now(horloge.withZone(FUSEAU)))) {
                throw new IllegalArgumentException("La date de fin de validité est déjà passée");
            }
            // Valable jusqu'à la fin de ce jour-là : l'expiration tombe au début du lendemain
            expireLe = demande.valableJusquAu().plusDays(1).atStartOfDay(FUSEAU).toInstant();
        }

        // Refuse si l'email est déjà pris
        if (utilisateurRepository.findByEmail(email).isPresent()) {
            throw new IllegalArgumentException("Cet email est déjà utilisé");
        }

        String motDePasseProvisoire = generateurMotDePasse.generer();

        // Le rôle n'est jamais choisi par le client : un compte créé ici est toujours un simple utilisateur
        Utilisateur nouveau = new Utilisateur(email, pseudo, passwordEncoder.encode(motDePasseProvisoire), Role.USER);
        nouveau.setExpireLe(expireLe);
        nouveau.setDoitChangerMotDePasse(true);

        Utilisateur enregistre = utilisateurRepository.save(nouveau);
        return new CompteCree(CompteResume.de(enregistre, horloge.instant()), motDePasseProvisoire);
    }

    public List<CompteResume> listerComptes() {
        Instant maintenant = horloge.instant();
        return utilisateurRepository.findAll().stream()
                .sorted(Comparator.comparing(Utilisateur::getId))
                .map(utilisateur -> CompteResume.de(utilisateur, maintenant))
                .toList();
    }

    public void changerActivation(Long id, boolean actif, String emailAdministrateur) {
        Utilisateur utilisateur = trouver(id);
        refuserSiCompteDeLAdministrateur(utilisateur, emailAdministrateur,
                "Vous ne pouvez pas modifier l'état de votre propre compte");

        utilisateur.setActif(actif);
        utilisateurRepository.save(utilisateur);
    }

    public NouveauMotDePasse reinitialiserMotDePasse(Long id, String emailAdministrateur) {
        Utilisateur utilisateur = trouver(id);
        refuserSiCompteDeLAdministrateur(utilisateur, emailAdministrateur,
                "Pour votre propre compte, utilisez « Changer mon mot de passe »");

        String motDePasseProvisoire = generateurMotDePasse.generer();
        utilisateur.setMotDePasse(passwordEncoder.encode(motDePasseProvisoire));
        utilisateur.setDoitChangerMotDePasse(true);
        // Les jetons déjà émis (par exemple sur un téléphone perdu) cessent de fonctionner
        utilisateur.invaliderLesJetons();
        utilisateurRepository.save(utilisateur);

        return new NouveauMotDePasse(motDePasseProvisoire);
    }

    public void supprimerCompte(Long id, String emailAdministrateur) {
        Utilisateur utilisateur = trouver(id);
        refuserSiCompteDeLAdministrateur(utilisateur, emailAdministrateur,
                "Vous ne pouvez pas supprimer votre propre compte");

        utilisateurRepository.delete(utilisateur);
    }

    public ProfilUtilisateur profil(String email) {
        Utilisateur utilisateur = utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("Compte introuvable"));
        return new ProfilUtilisateur(utilisateur.getPseudo(), utilisateur.getRole(),
                utilisateur.isDoitChangerMotDePasse());
    }

    // Renvoie le compte modifié : l'appelant en tire un nouveau jeton, car les anciens sont invalidés
    public Utilisateur changerMotDePasse(String email, String ancienMotDePasse, String nouveauMotDePasse) {
        if (ancienMotDePasse == null || nouveauMotDePasse == null) {
            throw new IllegalArgumentException("Mot de passe actuel et nouveau mot de passe requis");
        }

        Utilisateur utilisateur = utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("Compte introuvable"));

        // On redemande l'ancien mot de passe : un jeton volé ne doit pas suffire à prendre le compte
        if (PolitiqueMotDePasse.depasseLaLimiteBcrypt(ancienMotDePasse)
                || !passwordEncoder.matches(ancienMotDePasse, utilisateur.getMotDePasse())) {
            throw new IllegalArgumentException("Mot de passe actuel incorrect");
        }

        String motif = PolitiqueMotDePasse.motifDeRefus(nouveauMotDePasse);
        if (motif != null) {
            throw new IllegalArgumentException("Nouveau mot de passe refusé : " + motif);
        }

        if (nouveauMotDePasse.equals(ancienMotDePasse)) {
            throw new IllegalArgumentException("Le nouveau mot de passe doit être différent de l'actuel");
        }

        utilisateur.setMotDePasse(passwordEncoder.encode(nouveauMotDePasse));
        utilisateur.setDoitChangerMotDePasse(false);
        // Un jeton volé avant le changement ne doit plus servir
        utilisateur.invaliderLesJetons();
        return utilisateurRepository.save(utilisateur);
    }

    private Utilisateur trouver(Long id) {
        return utilisateurRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Compte introuvable"));
    }

    // Garde-fou : un administrateur ne peut pas se désactiver ni se supprimer lui-même et s'enfermer dehors
    private void refuserSiCompteDeLAdministrateur(Utilisateur cible, String emailAdministrateur, String message) {
        if (cible.getEmail().equals(AdresseEmail.normaliser(emailAdministrateur))) {
            throw new IllegalArgumentException(message);
        }
    }
}
