package com.example.demo.dto;

import com.example.demo.model.Panier;

import java.math.BigDecimal;
import java.util.List;

// Le panier tel que l'API le renvoie, après CHAQUE action sur le panier
// (lire, ajouter, modifier, retirer). Le front remplace simplement son
// panier par celui-ci : il ne calcule jamais un total lui-même.
//
// nombreArticles : la somme des quantités (2 t-shirts bleus + 1 noir = 3),
// affiché dans la pastille de l'en-tête.
public record PanierReponse(
        List<LignePanierReponse> lignes,
        int nombreArticles,
        BigDecimal total) {

    // Pas encore de panier : même format, vide. Le front n'a pas de cas
    // particulier à gérer.
    public static PanierReponse vide() {
        return new PanierReponse(List.of(), 0, BigDecimal.ZERO);
    }

    public static PanierReponse depuis(Panier panier) {
        List<LignePanierReponse> lignes = panier.getLignes().stream()
                .map(LignePanierReponse::depuis)
                .toList();
        int nombreArticles = lignes.stream().mapToInt(LignePanierReponse::quantite).sum();
        BigDecimal total = lignes.stream()
                .map(LignePanierReponse::total)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new PanierReponse(lignes, nombreArticles, total);
    }
}
