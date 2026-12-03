package com.example.demo.service;

// Commande demandée avec un panier vide (ou sans panier).
// Traduite en 400 par GestionnaireErreurs.
public class PanierVideException extends RuntimeException {

    public PanierVideException() {
        super("Votre panier est vide");
    }
}
