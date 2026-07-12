package com.portail.repository;

import com.portail.modele.Utilisateur;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long> {

    // Spring génère la requête à partir du nom : recherche par email.
    Optional<Utilisateur> findByEmail(String email);
}