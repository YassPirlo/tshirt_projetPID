package com.example.demo.dto;

import com.example.demo.model.Commande;
import com.example.demo.model.LigneCommande;
import com.example.demo.model.StatutCommande;
import com.example.demo.model.Transporteur;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

// Une commande telle que l'API la renvoie (format « Commande » du contrat,
// onglet « Règles communes »). Utilisée par POST /api/commandes, et par
// les routes de lecture de Lauryne (GET /api/commandes/{id} et
// GET /api/commandes).
//
// Jamais l'entité elle-même : la réponse ne contient ni l'id du compte ni
// la référence du paiement chez Stripe.
public record CommandeReponse(
        Long id,
        LocalDateTime date,
        StatutCommande statut,
        List<Ligne> lignes,
        BigDecimal sousTotal,
        TransporteurChoisi transporteur,
        BigDecimal fraisPort,
        BigDecimal total,
        AdresseLivraison adresseLivraison,
        String moyenPaiement) {

    // Une ligne : nom et prix tels qu'ils étaient au moment de la commande
    public record Ligne(String nom, BigDecimal prixUnitaire, int quantite, BigDecimal total) {

        static Ligne depuis(LigneCommande ligne) {
            return new Ligne(ligne.getNom(), ligne.getPrixUnitaire(),
                    ligne.getQuantite(), ligne.getTotal());
        }
    }

    // {"code": "BPOST_DOMICILE", "nom": "bpost à domicile"}
    public record TransporteurChoisi(String code, String nom) {

        static TransporteurChoisi depuis(Transporteur transporteur) {
            return new TransporteurChoisi(transporteur.getCode(), transporteur.getNom());
        }
    }

    public static CommandeReponse depuis(Commande commande) {
        return new CommandeReponse(
                commande.getId(),
                commande.getDate(),
                commande.getStatut(),
                commande.getLignes().stream().map(Ligne::depuis).toList(),
                commande.getSousTotal(),
                TransporteurChoisi.depuis(commande.getTransporteur()),
                commande.getFraisPort(),
                commande.getTotal(),
                AdresseLivraison.depuis(commande),
                commande.getMoyenPaiement());
    }
}
