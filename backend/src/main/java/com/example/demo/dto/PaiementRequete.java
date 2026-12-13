package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;

// Corps de POST /api/commandes/{id}/paiement (US10) : {"moyen": "BANCONTACT"}.
// Codes acceptés : ceux de MoyenPaiement (CARTE_CREDIT, CARTE_DEBIT,
// BANCONTACT, PAYPAL, VIREMENT, PAYSAFECARD). Aucun montant : le serveur
// prend le total de la commande en base.
public record PaiementRequete(
        @NotBlank(message = "Choisissez un moyen de paiement")
        String moyen) {
}
