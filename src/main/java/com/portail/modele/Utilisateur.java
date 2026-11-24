package com.portail.modele;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import jakarta.persistence.EnumType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import org.hibernate.annotations.ColumnDefault;

import java.time.Instant;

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

    // Date de création du compte, renseignée à l'enregistrement
    private Instant creeLe;

    // Compte invité : à partir de cet instant, la connexion est refusée (null = sans limite)
    private Instant expireLe;

    // Vrai tant que l'utilisateur n'a pas remplacé le mot de passe provisoire choisi par l'administrateur.
    // La valeur par défaut permet à Hibernate d'ajouter la colonne à une table qui contient déjà des comptes.
    @ColumnDefault("false")
    private boolean doitChangerMotDePasse;

    // Numéro inscrit dans chaque jeton : l'augmenter invalide tous les jetons déjà émis pour ce compte
    @ColumnDefault("0")
    private int versionJeton;

    public Utilisateur() {
    }

    public Utilisateur(String email, String pseudo, String motDePasse, Role role) {
        this.email = email;
        this.pseudo = pseudo;
        this.motDePasse = motDePasse;
        this.role = role;
        this.actif = true;
    }

    @PrePersist
    void avantInsertion() {
        if (creeLe == null) {
            creeLe = Instant.now();
        }
    }

    // Un compte peut se connecter s'il est actif et si sa date d'expiration n'est pas passée
    public boolean estUtilisable(Instant maintenant) {
        return actif && (expireLe == null || maintenant.isBefore(expireLe));
    }

    public void invaliderLesJetons() {
        versionJeton++;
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

    public Instant getCreeLe() {
        return creeLe;
    }

    public Instant getExpireLe() {
        return expireLe;
    }

    public boolean isDoitChangerMotDePasse() {
        return doitChangerMotDePasse;
    }

    public int getVersionJeton() {
        return versionJeton;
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

    public void setExpireLe(Instant expireLe) {
        this.expireLe = expireLe;
    }

    public void setDoitChangerMotDePasse(boolean doitChangerMotDePasse) {
        this.doitChangerMotDePasse = doitChangerMotDePasse;
    }
}
