package com.portail.repository;

import com.portail.modele.EvenementPortail;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EvenementRepository extends JpaRepository<EvenementPortail, Long> {

    // Les 50 derniers événements, du plus récent au plus ancien (l'identifiant départage deux événements simultanés)
    List<EvenementPortail> findTop50ByOrderByDateHeureDescIdDesc();
}
