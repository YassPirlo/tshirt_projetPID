package com.example.demo.service;

import com.example.demo.model.LignePanier;

// Quantité d'une ligne hors des bornes 1 à 99 : ajout au-delà de 99
// (étape 3) ou modification de la quantité (étape 4).
// Traduite en 400 par GestionnaireErreurs.
public class QuantiteInvalideException extends RuntimeException {

    public QuantiteInvalideException() {
        super("La quantité doit être comprise entre " + LignePanier.QUANTITE_MIN
                + " et " + LignePanier.QUANTITE_MAX);
    }
}
