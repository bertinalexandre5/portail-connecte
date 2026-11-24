package com.portail.service;

import com.portail.dto.EvenementHistorique;
import com.portail.modele.EtatPorte;
import com.portail.modele.EvenementPortail;
import com.portail.modele.PorteCommande;
import com.portail.modele.Role;
import com.portail.modele.Utilisateur;
import com.portail.repository.EvenementRepository;
import com.portail.repository.UtilisateurRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PortailServiceTest {

    private static final Instant MAINTENANT = Instant.parse("2026-11-24T10:00:00Z");

    private PorteCommande porte;
    private EvenementRepository evenementRepository;
    private UtilisateurRepository utilisateurRepository;
    private PortailService service;

    @BeforeEach
    void preparer() {
        porte = mock(PorteCommande.class);
        evenementRepository = mock(EvenementRepository.class);
        utilisateurRepository = mock(UtilisateurRepository.class);
        service = new PortailService(porte, evenementRepository, utilisateurRepository,
                Clock.fixed(MAINTENANT, ZoneOffset.UTC));

        when(utilisateurRepository.findByEmail("marie@example.org"))
                .thenReturn(Optional.of(new Utilisateur("marie@example.org", "Marie", "hash", Role.USER)));
        when(porte.lireEtat()).thenReturn(EtatPorte.OUVERT);
    }

    private EvenementPortail evenementEnregistre() {
        ArgumentCaptor<EvenementPortail> capture = ArgumentCaptor.forClass(EvenementPortail.class);
        verify(evenementRepository).save(capture.capture());
        return capture.getValue();
    }

    @Test
    void enregistreLOuvertureAvecLePseudoEtLInstantExact() {
        EtatPorte etat = service.ouvrirPortail("marie@example.org");

        verify(porte).ouvrir();
        assertEquals(EtatPorte.OUVERT, etat);
        EvenementPortail evenement = evenementEnregistre();
        assertEquals("OUVERTURE", evenement.getTypeAction());
        assertEquals("Marie", evenement.getAuteur());
        assertEquals(MAINTENANT, evenement.getDateHeure());
    }

    @Test
    void enregistreLaFermetureAvecLePseudo() {
        service.fermerPortail("marie@example.org");

        verify(porte).fermer();
        EvenementPortail evenement = evenementEnregistre();
        assertEquals("FERMETURE", evenement.getTypeAction());
        assertEquals("Marie", evenement.getAuteur());
    }

    @Test
    void gardeLEmailQuandLeCompteEstIntrouvable() {
        service.ouvrirPortail("inconnu@example.org");

        assertEquals("inconnu@example.org", evenementEnregistre().getAuteur());
    }

    @Test
    void renvoieLHistoriqueDuPlusRecentAuPlusAncien() {
        Instant avant = MAINTENANT.minusSeconds(60);
        when(evenementRepository.findTop50ByOrderByDateHeureDescIdDesc()).thenReturn(List.of(
                new EvenementPortail("FERMETURE", MAINTENANT, "Marie"),
                new EvenementPortail("OUVERTURE", avant, "Paul")));

        List<EvenementHistorique> historique = service.consulterHistorique();

        assertEquals(List.of(
                new EvenementHistorique("FERMETURE", MAINTENANT, "Marie"),
                new EvenementHistorique("OUVERTURE", avant, "Paul")), historique);
    }
}
