package com.example.demo.service;

// Sprint 3, paiement (US10). Commande qui n'est plus en attente de paiement : déjà payée,
// expédiée ou annulée (409). Empêche de payer deux fois.
public class CommandeNonPayableException extends RuntimeException {
}
