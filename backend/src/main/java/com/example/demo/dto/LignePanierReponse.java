package com.example.demo.dto;

import com.example.demo.model.LignePanier;
import com.example.demo.model.Produit;

import java.math.BigDecimal;

// Une ligne du panier, telle que l'API la renvoie (format « Panier » du
// contrat, onglet « Règles communes »).
//
// categorieId sert au front à ouvrir la fiche du produit :
// chemins.produit(categorieId, produitId).
// prixUnitaire vient TOUJOURS de la table produit, au moment de la lecture.
public record LignePanierReponse(
        Long id,
        Long produitId,
        Long categorieId,
        String nom,
        String imageUrl,
        BigDecimal prixUnitaire,
        int quantite,
        BigDecimal total) {

    public static LignePanierReponse depuis(LignePanier ligne) {
        Produit produit = ligne.getProduit();
        return new LignePanierReponse(
                ligne.getId(),
                produit.getId(),
                produit.getCategorie().getId(),
                produit.getNom(),
                produit.getImageUrl(),
                produit.getPrix(),
                ligne.getQuantite(),
                ligne.getTotal());
    }
}
