package com.portail.service;

import com.portail.dto.CompteCree;
import com.portail.dto.CompteResume;
import com.portail.dto.NouveauMotDePasse;
import com.portail.dto.ProfilUtilisateur;
import com.portail.modele.Role;
import com.portail.modele.Utilisateur;
import com.portail.repository.UtilisateurRepository;
import com.portail.securite.DemandeCreationCompte;
import com.portail.securite.GenerateurMotDePasse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UtilisateurServiceTest {

    private static final String EMAIL = "marie@example.org";
    private static final String ADMIN = "admin@example.org";
    private static final String ANCIEN = "ancien-mot-de-passe-42";
    private static final String NOUVEAU = "nouveau-mot-de-passe-77";
    private static final String PROVISOIRE = "Xk7m-Rt9p-Qw3n-Zb4c";

    // Mardi 24 novembre 2026, 11h à Paris
    private static final Instant MAINTENANT = Instant.parse("2026-11-24T10:00:00Z");

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();

    private UtilisateurRepository repository;
    private UtilisateurService service;
    private Utilisateur marie;

    @BeforeEach
    void preparer() {
        repository = mock(UtilisateurRepository.class);
        GenerateurMotDePasse generateur = mock(GenerateurMotDePasse.class);
        when(generateur.generer()).thenReturn(PROVISOIRE);
        service = new UtilisateurService(repository, encoder, generateur, Clock.fixed(MAINTENANT, ZoneOffset.UTC));

        marie = utilisateur(1L, EMAIL, "Marie", Role.USER);
        marie.setMotDePasse(encoder.encode(ANCIEN));
        when(repository.findByEmail(EMAIL)).thenReturn(Optional.of(marie));
        when(repository.findById(1L)).thenReturn(Optional.of(marie));
        when(repository.save(any(Utilisateur.class))).thenAnswer(appel -> appel.getArgument(0));
    }

    private Utilisateur utilisateur(Long id, String email, String pseudo, Role role) {
        Utilisateur utilisateur = new Utilisateur(email, pseudo, "hash", role);
        ReflectionTestUtils.setField(utilisateur, "id", id);
        return utilisateur;
    }

    private DemandeCreationCompte demande(String email, String pseudo, LocalDate valableJusquAu) {
        return new DemandeCreationCompte(email, pseudo, valableJusquAu);
    }

    private Utilisateur compteEnregistre() {
        ArgumentCaptor<Utilisateur> capture = ArgumentCaptor.forClass(Utilisateur.class);
        verify(repository).save(capture.capture());
        return capture.getValue();
    }

    // ---- changerMotDePasse ----

    @Test
    void changeLeMotDePasseEtLeStockeHache() {
        Utilisateur modifie = service.changerMotDePasse(EMAIL, ANCIEN, NOUVEAU);

        verify(repository).save(marie);
        assertEquals(marie, modifie);
        assertTrue(encoder.matches(NOUVEAU, marie.getMotDePasse()));
    }

    @Test
    void invalideLesAnciensJetonsEtLeveLObligationDeChangement() {
        marie.setDoitChangerMotDePasse(true);

        service.changerMotDePasse(EMAIL, ANCIEN, NOUVEAU);

        assertEquals(1, marie.getVersionJeton());
        assertFalse(marie.isDoitChangerMotDePasse());
    }

    @Test
    void refuseUnAncienMotDePasseFaux() {
        assertThrows(IllegalArgumentException.class,
                () -> service.changerMotDePasse(EMAIL, "faux-mot-de-passe-00", NOUVEAU));

        verify(repository, never()).save(any());
        assertTrue(encoder.matches(ANCIEN, marie.getMotDePasse()));
        assertEquals(0, marie.getVersionJeton());
    }

    @Test
    void refuseUnAncienMotDePasseDeDepassantPas72Octets() {
        IllegalArgumentException erreur = assertThrows(IllegalArgumentException.class,
                () -> service.changerMotDePasse(EMAIL, "a".repeat(73), NOUVEAU));

        assertEquals("Mot de passe actuel incorrect", erreur.getMessage());
    }

    @Test
    void refuseUnNouveauMotDePasseTropCourt() {
        assertThrows(IllegalArgumentException.class,
                () -> service.changerMotDePasse(EMAIL, ANCIEN, "court123"));

        verify(repository, never()).save(any());
    }

    @Test
    void refuseUnNouveauMotDePasseQuiDepasse72Octets() {
        assertThrows(IllegalArgumentException.class,
                () -> service.changerMotDePasse(EMAIL, ANCIEN, "a".repeat(73)));

        verify(repository, never()).save(any());
    }

    @Test
    void refuseUnNouveauMotDePasseIdentiqueALAncien() {
        assertThrows(IllegalArgumentException.class,
                () -> service.changerMotDePasse(EMAIL, ANCIEN, ANCIEN));

        verify(repository, never()).save(any());
    }

    @Test
    void refuseUnCompteInconnu() {
        IllegalArgumentException erreur = assertThrows(IllegalArgumentException.class,
                () -> service.changerMotDePasse("inconnu@example.org", ANCIEN, NOUVEAU));

        assertEquals("Compte introuvable", erreur.getMessage());
    }

    @Test
    void refuseLesChampsAbsents() {
        assertThrows(IllegalArgumentException.class, () -> service.changerMotDePasse(EMAIL, null, NOUVEAU));
        assertThrows(IllegalArgumentException.class, () -> service.changerMotDePasse(EMAIL, ANCIEN, null));
    }

    // ---- creerCompte ----

    @Test
    void creeUnCompteUtilisateurAvecUnMotDePasseProvisoire() {
        CompteCree cree = service.creerCompte(demande("  Paul@Example.ORG ", "  Paul  ", null));

        Utilisateur enregistre = compteEnregistre();
        assertEquals("paul@example.org", enregistre.getEmail());
        assertEquals("Paul", enregistre.getPseudo());
        assertEquals(Role.USER, enregistre.getRole());
        assertTrue(enregistre.isActif());
        assertTrue(enregistre.isDoitChangerMotDePasse());
        assertNull(enregistre.getExpireLe());
        assertTrue(encoder.matches(PROVISOIRE, enregistre.getMotDePasse()));
        assertEquals(PROVISOIRE, cree.motDePasseProvisoire());
        assertEquals("paul@example.org", cree.compte().email());
    }

    @Test
    void lePremierJourDeValiditeFinitAMinuitHeureFrancaiseEnHiver() {
        service.creerCompte(demande("paul@example.org", "Paul", LocalDate.of(2026, 12, 1)));

        // Fin du 1er décembre à Paris (UTC+1) = 1er décembre 23h00 UTC
        assertEquals(Instant.parse("2026-12-01T23:00:00Z"), compteEnregistre().getExpireLe());
    }

    @Test
    void lePremierJourDeValiditeFinitAMinuitHeureFrancaiseEnEte() {
        service.creerCompte(demande("paul@example.org", "Paul", LocalDate.of(2027, 7, 14)));

        // Fin du 14 juillet à Paris (UTC+2) = 14 juillet 22h00 UTC
        assertEquals(Instant.parse("2027-07-14T22:00:00Z"), compteEnregistre().getExpireLe());
    }

    @Test
    void accepteUneValiditeQuiFinitAujourdHuiMaisPasHier() {
        service.creerCompte(demande("paul@example.org", "Paul", LocalDate.of(2026, 11, 24)));

        assertThrows(IllegalArgumentException.class,
                () -> service.creerCompte(demande("jean@example.org", "Jean", LocalDate.of(2026, 11, 23))));
    }

    @Test
    void refuseUnEmailDejaPrisMemeEcritAutrement() {
        IllegalArgumentException erreur = assertThrows(IllegalArgumentException.class,
                () -> service.creerCompte(demande("MARIE@example.org", "Paul", null)));

        assertEquals("Cet email est déjà utilisé", erreur.getMessage());
        verify(repository, never()).save(any());
    }

    @Test
    void refuseUnEmailVideOuInvalide() {
        assertThrows(IllegalArgumentException.class, () -> service.creerCompte(demande("   ", "Paul", null)));
        assertThrows(IllegalArgumentException.class, () -> service.creerCompte(demande(null, "Paul", null)));
        assertThrows(IllegalArgumentException.class, () -> service.creerCompte(demande("pas-un-email", "Paul", null)));
        assertThrows(IllegalArgumentException.class, () -> service.creerCompte(demande("a@b", "Paul", null)));
        assertThrows(IllegalArgumentException.class,
                () -> service.creerCompte(demande("a".repeat(250) + "@example.org", "Paul", null)));

        verify(repository, never()).save(any());
    }

    @Test
    void refuseUnPseudoVideTropLongOuAvecDesCaracteresDeControle() {
        assertThrows(IllegalArgumentException.class, () -> service.creerCompte(demande("p@example.org", "  ", null)));
        assertThrows(IllegalArgumentException.class, () -> service.creerCompte(demande("p@example.org", null, null)));
        assertThrows(IllegalArgumentException.class,
                () -> service.creerCompte(demande("p@example.org", "a".repeat(41), null)));
        assertThrows(IllegalArgumentException.class,
                () -> service.creerCompte(demande("p@example.org", "Pa\nul", null)));

        verify(repository, never()).save(any());
    }

    @Test
    void laReponseNeContientJamaisLeMotDePasseDuCompte() {
        List<String> champs = Arrays.stream(CompteResume.class.getRecordComponents())
                .map(composant -> composant.getName().toLowerCase())
                .toList();

        assertTrue(champs.stream().noneMatch(nom -> nom.contains("motdepasse") || nom.contains("hash")));
    }

    // ---- listerComptes ----

    @Test
    void listeLesComptesParIdentifiantEtIndiqueLesComptesExpires() {
        Utilisateur invite = utilisateur(3L, "invite@example.org", "Invité", Role.USER);
        invite.setExpireLe(MAINTENANT.minusSeconds(1));
        Utilisateur admin = utilisateur(2L, ADMIN, "Admin", Role.ADMIN);
        when(repository.findAll()).thenReturn(List.of(invite, admin, marie));

        List<CompteResume> comptes = service.listerComptes();

        assertEquals(List.of(1L, 2L, 3L), comptes.stream().map(CompteResume::id).toList());
        assertFalse(comptes.get(0).expire());
        assertTrue(comptes.get(2).expire());
    }

    // ---- changerActivation, reinitialiserMotDePasse, supprimerCompte ----

    @Test
    void desactiveUnAutreCompte() {
        service.changerActivation(1L, false, ADMIN);

        assertFalse(marie.isActif());
        verify(repository).save(marie);
    }

    @Test
    void unAdministrateurNePeutPasSeDesactiverLuiMeme() {
        Utilisateur admin = utilisateur(2L, ADMIN, "Admin", Role.ADMIN);
        when(repository.findById(2L)).thenReturn(Optional.of(admin));

        assertThrows(IllegalArgumentException.class, () -> service.changerActivation(2L, false, ADMIN));
        // L'e-mail de l'administrateur peut arriver sous une autre forme que celle stockée
        assertThrows(IllegalArgumentException.class, () -> service.changerActivation(2L, false, " ADMIN@Example.org "));

        assertTrue(admin.isActif());
        verify(repository, never()).save(any());
    }

    @Test
    void refuseDeModifierUnCompteInconnu() {
        IllegalArgumentException erreur = assertThrows(IllegalArgumentException.class,
                () -> service.changerActivation(99L, false, ADMIN));

        assertEquals("Compte introuvable", erreur.getMessage());
    }

    @Test
    void reinitialiseLeMotDePasseEtInvalideLesJetons() {
        NouveauMotDePasse nouveau = service.reinitialiserMotDePasse(1L, ADMIN);

        assertEquals(PROVISOIRE, nouveau.motDePasseProvisoire());
        assertTrue(encoder.matches(PROVISOIRE, marie.getMotDePasse()));
        assertTrue(marie.isDoitChangerMotDePasse());
        assertEquals(1, marie.getVersionJeton());
        verify(repository).save(marie);
    }

    @Test
    void unAdministrateurNePeutPasReinitialiserSonPropreMotDePasse() {
        Utilisateur admin = utilisateur(2L, ADMIN, "Admin", Role.ADMIN);
        when(repository.findById(2L)).thenReturn(Optional.of(admin));

        assertThrows(IllegalArgumentException.class, () -> service.reinitialiserMotDePasse(2L, ADMIN));

        verify(repository, never()).save(any());
    }

    @Test
    void supprimeUnAutreCompte() {
        service.supprimerCompte(1L, ADMIN);

        verify(repository).delete(marie);
    }

    @Test
    void unAdministrateurNePeutPasSeSupprimerLuiMeme() {
        Utilisateur admin = utilisateur(2L, ADMIN, "Admin", Role.ADMIN);
        when(repository.findById(2L)).thenReturn(Optional.of(admin));

        assertThrows(IllegalArgumentException.class, () -> service.supprimerCompte(2L, ADMIN));

        verify(repository, never()).delete(any());
    }

    // ---- profil ----

    @Test
    void donneLeProfilDeLUtilisateurConnecte() {
        marie.setDoitChangerMotDePasse(true);

        ProfilUtilisateur profil = service.profil(EMAIL);

        assertEquals("Marie", profil.pseudo());
        assertEquals(Role.USER, profil.role());
        assertTrue(profil.doitChangerMotDePasse());
        assertNotNull(profil);
    }
}
