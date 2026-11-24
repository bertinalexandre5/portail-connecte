package com.portail.dto;

import java.time.Instant;

// Une ligne de l'historique : l'action, l'instant exact (UTC) et le pseudo de la personne qui l'a faite
public record EvenementHistorique(String typeAction, Instant dateHeure, String auteur) {
}
