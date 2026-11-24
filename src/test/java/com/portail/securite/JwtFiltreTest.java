package com.portail.securite;

import com.portail.modele.Role;
import com.portail.modele.Utilisateur;
import com.portail.repository.UtilisateurRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JwtFiltreTest {

    private static final String EMAIL = "marie@example.org";
    private static final Instant MAINTENANT = Instant.parse("2026-11-24T10:00:00Z");

    private final JwtService jwtService =
            new JwtService("une-cle-de-test-assez-longue-pour-signer-les-jetons-0123456789");

    private UtilisateurRepository repository;
    private JwtFiltre filtre;
    private Utilisateur marie;

    @BeforeEach
    void preparer() {
        repository = mock(UtilisateurRepository.class);
        filtre = new JwtFiltre(jwtService, repository, Clock.fixed(MAINTENANT, ZoneOffset.UTC));

        marie = new Utilisateur(EMAIL, "Marie", "hash", Role.USER);
        when(repository.findByEmail(EMAIL)).thenReturn(Optional.of(marie));
    }

    @AfterEach
    void nettoyer() {
        SecurityContextHolder.clearContext();
    }

    // Fait passer une requête dans le filtre et renvoie l'authentification qu'il a installée (null si aucune)
    private Authentication passer(String enteteAuthorization) throws Exception {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        if (enteteAuthorization != null) {
            requete.addHeader("Authorization", enteteAuthorization);
        }
        MockFilterChain chaine = new MockFilterChain();

        filtre.doFilter(requete, new MockHttpServletResponse(), chaine);

        // Dans tous les cas la requête continue son chemin : c'est la configuration qui accepte ou refuse la route
        assertNotNull(chaine.getRequest());
        return SecurityContextHolder.getContext().getAuthentication();
    }

    private String roleAccorde(Authentication authentification) {
        return authentification.getAuthorities().stream().map(GrantedAuthority::getAuthority).findFirst().orElse(null);
    }

    @Test
    void accepteUnJetonValideEtDonneLeRoleDuCompte() throws Exception {
        Authentication authentification = passer("Bearer " + jwtService.genererToken(marie));

        assertNotNull(authentification);
        assertEquals(EMAIL, authentification.getName());
        assertEquals("ROLE_USER", roleAccorde(authentification));
    }

    @Test
    void neFaitRienSansEnteteOuAvecUnJetonInvalide() throws Exception {
        assertNull(passer(null));
        assertNull(passer("Bearer n-importe-quoi"));
        assertNull(passer("Basic abcdef"));
    }

    @Test
    void refuseUnJetonSigneAvecUneAutreCle() throws Exception {
        JwtService autre = new JwtService("une-autre-cle-de-test-assez-longue-pour-signer-9876543210");

        assertNull(passer("Bearer " + autre.genererToken(marie)));
    }

    @Test
    void refuseUnCompteDesactive() throws Exception {
        String jeton = jwtService.genererToken(marie);
        marie.setActif(false);

        assertNull(passer("Bearer " + jeton));
    }

    @Test
    void refuseUnCompteExpire() throws Exception {
        String jeton = jwtService.genererToken(marie);
        marie.setExpireLe(MAINTENANT.minusSeconds(1));

        assertNull(passer("Bearer " + jeton));
    }

    @Test
    void accepteUnCompteDontLExpirationEstDansLeFutur() throws Exception {
        String jeton = jwtService.genererToken(marie);
        marie.setExpireLe(MAINTENANT.plusSeconds(60));

        assertNotNull(passer("Bearer " + jeton));
    }

    @Test
    void refuseUnJetonEmisAvantUnChangementDeMotDePasse() throws Exception {
        String ancienJeton = jwtService.genererToken(marie);

        marie.invaliderLesJetons();

        assertNull(passer("Bearer " + ancienJeton));
        // Le jeton émis après le changement, lui, est accepté
        assertNotNull(passer("Bearer " + jwtService.genererToken(marie)));
    }

    @Test
    void neDonneAucunRoleTantQueLeMotDePasseProvisoireNEstPasChange() throws Exception {
        marie.setDoitChangerMotDePasse(true);

        Authentication authentification = passer("Bearer " + jwtService.genererToken(marie));

        assertNotNull(authentification);
        assertEquals("ROLE_MOT_DE_PASSE_A_CHANGER", roleAccorde(authentification));
    }

    @Test
    void neFaitRienPourUnCompteInconnu() throws Exception {
        Utilisateur fantome = new Utilisateur("fantome@example.org", "Fantôme", "hash", Role.USER);

        assertNull(passer("Bearer " + jwtService.genererToken(fantome)));
    }
}
