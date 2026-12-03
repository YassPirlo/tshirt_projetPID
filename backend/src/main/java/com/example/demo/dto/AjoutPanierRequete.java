package com.example.demo.dto;

import jakarta.validation.constraints.NotNull;

// Corps de POST /api/panier/lignes : {"produitId": 3}
//
// Seulement l'id du produit. Pas de prix, pas de nom : le serveur les
// relit dans la table produit, il ne croit jamais le navigateur.
// Pas de quantité non plus : chaque ajout compte pour 1 (US9).
public record AjoutPanierRequete(
        @NotNull(message = "Le produit est obligatoire")
        Long produitId) {
}
