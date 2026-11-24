package com.portail.controller;

import com.portail.modele.Role;
import com.portail.modele.Utilisateur;
import com.portail.repository.UtilisateurRepository;
import com.portail.securite.DemandeConnexion;
import com.portail.securite.JwtService;
import com.portail.securite.LimiteurTentativesConnexion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthControllerTest {

    private static final String EMAIL = "marie@example.org";
    private static final String MOT_DE_PASSE = "un-mot-de-passe-solide-42";
    private static final String IP = "192.0.2.10";
    private static final String MESSAGE_ECHEC = "Identifiants invalides";

    // Vrai encodeur BCrypt, espionné pour compter combien de fois un mot de passe est comparé
    private final PasswordEncoder encoder = spy(new BCryptPasswordEncoder());

    private UtilisateurRepository repository;
    private JwtService jwtService;
    private AuthController controller;
    private Utilisateur marie;

    @BeforeEach
    void preparer() {
        repository = mock(UtilisateurRepository.class);
        jwtService = mock(JwtService.class);
        controller = new AuthController(repository, encoder, jwtService,
                new LimiteurTentativesConnexion(Clock.systemUTC()), Clock.systemUTC());

        marie = new Utilisateur(EMAIL, "Marie", encoder.encode(MOT_DE_PASSE), Role.USER);
        when(repository.findByEmail(EMAIL)).thenReturn(Optional.of(marie));
        when(jwtService.genererToken(marie)).thenReturn("jeton-de-test");
    }

    private ResponseEntity<?> connexion(String ip, String email, String motDePasse) {
        DemandeConnexion demande = new DemandeConnexion();
        demande.setEmail(email);
        demande.setMotDePasse(motDePasse);

        MockHttpServletRequest requete = new MockHttpServletRequest();
        requete.setRemoteAddr(ip);
        return controller.login(demande, requete);
    }

    @Test
    void renvoieUnJetonQuandLesIdentifiantsSontBons() {
        ResponseEntity<?> reponse = connexion(IP, EMAIL, MOT_DE_PASSE);

        assertEquals(200, reponse.getStatusCode().value());
        assertEquals("jeton-de-test", reponse.getBody());
    }

    @Test
    void accepteUnEmailEnMajusculesAvecDesEspaces() {
        ResponseEntity<?> reponse = connexion(IP, "  MARIE@Example.org ", MOT_DE_PASSE);

        assertEquals(200, reponse.getStatusCode().value());
    }

    @Test
    void refuseUnMauvaisMotDePasse() {
        ResponseEntity<?> reponse = connexion(IP, EMAIL, "mauvais-mot-de-passe");

        assertEquals(401, reponse.getStatusCode().value());
        assertEquals(MESSAGE_ECHEC, reponse.getBody());
    }

    @Test
    void refuseUnEmailInconnuAvecLeMemeMessageQuUnMauvaisMotDePasse() {
        ResponseEntity<?> reponse = connexion(IP, "inconnu@example.org", MOT_DE_PASSE);

        assertEquals(401, reponse.getStatusCode().value());
        assertEquals(MESSAGE_ECHEC, reponse.getBody());
    }

    @Test
    void compareLeMotDePasseMemePourUnEmailInconnu() {
        connexion(IP, "inconnu@example.org", MOT_DE_PASSE);

        // Même travail de calcul que pour un vrai compte : la durée de réponse ne trahit pas l'absence du compte
        verify(encoder).matches(eq(MOT_DE_PASSE), anyString());
    }

    @Test
    void refuseUnCompteDesactiveAvecLeMemeMessageEtSansJeton() {
        marie.setActif(false);

        ResponseEntity<?> reponse = connexion(IP, EMAIL, MOT_DE_PASSE);

        assertEquals(401, reponse.getStatusCode().value());
        assertEquals(MESSAGE_ECHEC, reponse.getBody());
        verify(jwtService, never()).genererToken(marie);
    }

    @Test
    void refuseUnCompteExpireAvecLeMemeMessage() {
        marie.setExpireLe(Instant.now().minusSeconds(60));

        ResponseEntity<?> reponse = connexion(IP, EMAIL, MOT_DE_PASSE);

        assertEquals(401, reponse.getStatusCode().value());
        assertEquals(MESSAGE_ECHEC, reponse.getBody());
        verify(jwtService, never()).genererToken(marie);
    }

    @Test
    void refuseUnMotDePasseAbsent() {
        ResponseEntity<?> reponse = connexion(IP, EMAIL, null);

        assertEquals(401, reponse.getStatusCode().value());
    }

    @Test
    void refuseSansCalculUnMotDePasseDeDepassantPas72Octets() {
        ResponseEntity<?> reponse = connexion(IP, EMAIL, "a".repeat(73));

        assertEquals(401, reponse.getStatusCode().value());
        verify(encoder, never()).matches(anyString(), anyString());
    }

    @Test
    void bloqueApresCinqEchecsMemeAvecLeBonMotDePasse() {
        for (int i = 0; i < 5; i++) {
            assertEquals(401, connexion(IP, EMAIL, "mauvais-mot-de-passe").getStatusCode().value());
        }

        ResponseEntity<?> reponse = connexion(IP, EMAIL, MOT_DE_PASSE);

        assertEquals(429, reponse.getStatusCode().value());
        String attente = reponse.getHeaders().getFirst("Retry-After");
        assertNotNull(attente);
        assertTrue(Long.parseLong(attente) > 0 && Long.parseLong(attente) <= 15 * 60 + 1);
        verify(jwtService, never()).genererToken(marie);
        // Le mot de passe n'a été comparé que pour les 5 échecs : le blocage évite tout nouvel essai
        verify(encoder, times(5)).matches(anyString(), anyString());
    }

    @Test
    void uneConnexionReussieRemetLeCompteurAZero() {
        for (int i = 0; i < 4; i++) {
            connexion(IP, EMAIL, "mauvais-mot-de-passe");
        }
        assertEquals(200, connexion(IP, EMAIL, MOT_DE_PASSE).getStatusCode().value());

        for (int i = 0; i < 4; i++) {
            assertEquals(401, connexion(IP, EMAIL, "mauvais-mot-de-passe").getStatusCode().value());
        }
        assertEquals(200, connexion(IP, EMAIL, MOT_DE_PASSE).getStatusCode().value());
    }

    @Test
    void leBlocageNeTouchePasUneAutreAdresseIp() {
        for (int i = 0; i < 5; i++) {
            connexion(IP, EMAIL, "mauvais-mot-de-passe");
        }

        ResponseEntity<?> depuisUneAutreIp = connexion("198.51.100.7", EMAIL, MOT_DE_PASSE);

        assertEquals(200, depuisUneAutreIp.getStatusCode().value());
    }
}
