package com.example.demo.dto;

import com.example.demo.service.PaiementService;

// Réponse de POST /api/commandes/{id}/paiement (US10).
//
//  - Carte, Bancontact : clientSecret rempli. Le front le donne au
//    formulaire de Stripe (Payment Element) pour finir le paiement ; la
//    commande est encore EN_ATTENTE_PAIEMENT.
//  - Moyens simulés : clientSecret null, la commande est déjà PAYEE ; le
//    front ouvre directement la page de confirmation.
//
// La commande est toujours renvoyée, au format Commande du contrat.
public record PaiementReponse(String clientSecret, CommandeReponse commande) {

    public static PaiementReponse depuis(PaiementService.Resultat resultat) {
        return new PaiementReponse(resultat.clientSecret(),
                CommandeReponse.depuis(resultat.commande()));
    }
}
