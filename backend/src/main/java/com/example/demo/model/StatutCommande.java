package com.example.demo.model;

// Les étapes de la vie d'une commande (US10, US11).
//
// Une commande est créée EN_ATTENTE_PAIEMENT. Elle ne passe PAYEE que
// lorsque le serveur a vérifié le paiement lui-même (chez Stripe, ou
// paiement simulé) : jamais sur la seule parole du navigateur.
// EXPEDIEE et ANNULEE sont prévues pour la suite (gestion des commandes).
//
// En base, la colonne commande.statut contient le nom de la constante.
public enum StatutCommande {
    EN_ATTENTE_PAIEMENT,
    PAYEE,
    EXPEDIEE,
    ANNULEE
}
