package com.portail.modele;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.time.Instant;

@Entity
public class EvenementPortail {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String typeAction;

    // Instant exact (UTC) : la page le convertit en heure française à l'affichage
    private Instant dateHeure;

    // Pseudo de la personne, copié au moment de l'action : l'historique reste lisible si le compte est supprimé
    private String auteur;

    // Constructeur vide : OBLIGATOIRE pour JPA
    public EvenementPortail() {
    }

    public EvenementPortail(String typeAction, Instant dateHeure, String auteur) {
        this.typeAction = typeAction;
        this.dateHeure = dateHeure;
        this.auteur = auteur;
    }

    public Long getId() {
        return id;
    }

    public String getTypeAction() {
        return typeAction;
    }

    public Instant getDateHeure() {
        return dateHeure;
    }

    public String getAuteur() {
        return auteur;
    }
}
