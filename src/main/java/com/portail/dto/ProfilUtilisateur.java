package com.portail.dto;

import com.portail.modele.Role;

// Ce que la page a besoin de savoir sur l'utilisateur connecté
public record ProfilUtilisateur(String pseudo, Role role, boolean doitChangerMotDePasse) {
}
