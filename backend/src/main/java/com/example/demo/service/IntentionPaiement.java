package com.example.demo.service;

// Ce que PasserelleStripe renvoie après avoir créé un paiement chez Stripe
// (un « PaymentIntent ») :
//  - id : référence du paiement chez Stripe (pi_...), gardée dans la
//    commande pour pouvoir relire le paiement à la confirmation (étape 11) ;
//  - clientSecret : donné au navigateur, qui en a besoin pour afficher le
//    formulaire de carte de Stripe et finaliser CE paiement-là.
//
// Une classe à nous plutôt que PaymentIntent : le reste du code (et ses
// tests) ne dépend pas de la librairie Stripe.
public record IntentionPaiement(String id, String clientSecret) {
}
