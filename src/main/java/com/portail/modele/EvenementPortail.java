package com.portail.modele;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDateTime;

@Entity
public class EvenementPortail {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String typeAction;

    private LocalDateTime dateHeure;

    // Constructeur vide : OBLIGATOIRE pour JPA
    public EvenementPortail() {
    }

    // Constructeur pratique pour créer un événement
    public EvenementPortail(String typeAction, LocalDateTime dateHeure) {
        this.typeAction = typeAction;
        this.dateHeure = dateHeure;
    }

    // Getters
    public Long getId() {
        return id;
    }

    public String getTypeAction() {
        return typeAction;
    }

    public LocalDateTime getDateHeure() {
        return dateHeure;
    }
}