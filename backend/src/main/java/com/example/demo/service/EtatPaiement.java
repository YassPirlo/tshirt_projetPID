package com.example.demo.service;

// Ce que PasserelleStripe lit d'un paiement chez Stripe, pour le vérifier
// à la confirmation (US10, étape 11) :
//  - statut : "succeeded" quand l'argent est réellement pris ; sinon
//    "requires_payment_method" (refusé ou pas encore payé),
//    "requires_action" (authentification pas finie), "processing",
//    "canceled"… ;
//  - montantCentimes et devise : ce que Stripe a réellement encaissé ;
//  - idCommande : la commande notée dans le paiement à sa création
//    (metadata), ou null.
//
// Comme IntentionPaiement : une classe à nous, pour que PaiementService et
// ses tests ne dépendent pas de la librairie Stripe.
public record EtatPaiement(String statut, long montantCentimes, String devise, String idCommande) {

    public boolean estReussi() {
        return "succeeded".equals(statut);
    }
}
