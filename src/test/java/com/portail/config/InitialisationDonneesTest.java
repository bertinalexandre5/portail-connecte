package com.portail.config;

import com.portail.modele.Role;
import com.portail.modele.Utilisateur;
import com.portail.repository.UtilisateurRepository;
import com.portail.securite.PolitiqueMotDePasse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InitialisationDonneesTest {

    private static final String EMAIL = "proprietaire@example.org";
    private static final String MOT_DE_PASSE_VALIDE = "un-mot-de-passe-solide-42";

    private UtilisateurRepository repository;
    private final PasswordEncoder encoder = new BCryptPasswordEncoder();

    @BeforeEach
    void preparer() {
        repository = mock(UtilisateurRepository.class);
    }

    private InitialisationDonnees initialisation(String email, String motDePasse) {
        return new InitialisationDonnees(repository, encoder, email, motDePasse);
    }

    @Test
    void creeLAdminAvecUnMotDePasseHache() {
        when(repository.count()).thenReturn(0L);

        initialisation(EMAIL, MOT_DE_PASSE_VALIDE).run();

        ArgumentCaptor<Utilisateur> capture = ArgumentCaptor.forClass(Utilisateur.class);
        verify(repository).save(capture.capture());
        Utilisateur admin = capture.getValue();
        assertEquals(EMAIL, admin.getEmail());
        assertEquals(Role.ADMIN, admin.getRole());
        assertTrue(admin.isActif());
        assertNotEquals(MOT_DE_PASSE_VALIDE, admin.getMotDePasse());
        assertTrue(encoder.matches(MOT_DE_PASSE_VALIDE, admin.getMotDePasse()));
    }

    @Test
    void neFaitRienSiLaBaseContientDejaDesComptes() {
        when(repository.count()).thenReturn(1L);

        initialisation(EMAIL, MOT_DE_PASSE_VALIDE).run();

        verify(repository, never()).save(any());
    }

    @Test
    void neCreeAucunCompteSansEmail() {
        when(repository.count()).thenReturn(0L);

        initialisation("", MOT_DE_PASSE_VALIDE).run();

        verify(repository, never()).save(any());
    }

    @Test
    void neCreeAucunCompteSansMotDePasse() {
        when(repository.count()).thenReturn(0L);

        initialisation(EMAIL, "").run();

        verify(repository, never()).save(any());
    }

    @Test
    void refuseUnMotDePasseTropCourt() {
        when(repository.count()).thenReturn(0L);

        initialisation(EMAIL, "court123").run();

        verify(repository, never()).save(any());
    }

    @Test
    void refuseUnMotDePasseQuiDepasseLaLimiteBcrypt() {
        when(repository.count()).thenReturn(0L);

        initialisation(EMAIL, "a".repeat(PolitiqueMotDePasse.OCTETS_MAX + 1)).run();

        verify(repository, never()).save(any());
    }

    @Test
    void enregistreLEmailEnMinusculesSansEspaces() {
        when(repository.count()).thenReturn(0L);

        initialisation("  Proprietaire@Example.ORG ", MOT_DE_PASSE_VALIDE).run();

        ArgumentCaptor<Utilisateur> capture = ArgumentCaptor.forClass(Utilisateur.class);
        verify(repository).save(capture.capture());
        assertEquals("proprietaire@example.org", capture.getValue().getEmail());
    }
}
