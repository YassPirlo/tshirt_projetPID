package com.example.demo.service;

// Sprint 3, paiement (US10). Confirmation demandée alors que le paiement
// n'a pas abouti chez Stripe : refusé, abandonné, pas encore payé, ou
// montant différent du total de la commande (400).
public class PaiementNonAboutiException extends RuntimeException {
}
