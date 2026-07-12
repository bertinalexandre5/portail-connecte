package com.portail.modele;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import jakarta.persistence.EnumType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class Utilisateur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String email;

    private String pseudo;

    private String motDePasse;

    @Enumerated(EnumType.STRING)
    private Role role;

    private boolean actif;

    public Utilisateur() {
    }

    public Utilisateur(String email, String pseudo, String motDePasse, Role role) {
        this.email = email;
        this.pseudo = pseudo;
        this.motDePasse = motDePasse;
        this.role = role;
        this.actif = true;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPseudo() {
        return pseudo;
    }

    public String getMotDePasse() {
        return motDePasse;
    }

    public Role getRole() {
        return role;
    }

    public boolean isActif() {
        return actif;
    }

    public void setPseudo(String pseudo) {
        this.pseudo = pseudo;
    }

    public void setMotDePasse(String motDePasse) {
        this.motDePasse = motDePasse;
    }

    public void setActif(boolean actif) {
        this.actif = actif;
    }
}
