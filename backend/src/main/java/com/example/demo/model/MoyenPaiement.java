package com.example.demo.model;

import java.util.Arrays;
import java.util.Optional;

// Les moyens de paiement proposés sur la page Paiement (US10).
//
// Carte et Bancontact passent par Stripe (mode test) : le serveur crée un
// paiement chez Stripe et le navigateur saisit la carte directement chez
// eux, les numéros ne passent jamais par notre serveur.
// PayPal, virement et Paysafecard sont SIMULÉS : le backlog les demande,
// mais le projet n'a pas de compte chez ces fournisseurs. La commande est
// alors marquée payée tout de suite.
//
// Le code envoyé par le front est le nom de la constante ("BANCONTACT").
public enum MoyenPaiement {

    CARTE_CREDIT("Carte de crédit", true),
    CARTE_DEBIT("Carte de débit", true),
    BANCONTACT("Bancontact", true),
    PAYPAL("PayPal", false),
    VIREMENT("Virement bancaire", false),
    PAYSAFECARD("Paysafecard", false);

    private final String nom;
    private final boolean viaStripe;

    MoyenPaiement(String nom, boolean viaStripe) {
        this.nom = nom;
        this.viaStripe = viaStripe;
    }

    public String getCode() {
        return name();
    }

    public String getNom() {
        return nom;
    }

    public boolean isViaStripe() {
        return viaStripe;
    }

    // "BANCONTACT" -> BANCONTACT ; code inconnu ou absent -> vide.
    // Comme pour Transporteur : on compare aux constantes plutôt que
    // d'attraper l'exception de valueOf(), un code inconnu est un cas normal.
    public static Optional<MoyenPaiement> depuisCode(String code) {
        return Arrays.stream(values())
                .filter(moyen -> moyen.getCode().equals(code))
                .findFirst();
    }
}
