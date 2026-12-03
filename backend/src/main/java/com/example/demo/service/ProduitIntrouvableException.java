package com.example.demo.service;

// Ajout au panier d'un produit qui n'existe pas (id inventé, ou produit
// retiré de la boutique). Traduite en 404 par GestionnaireErreurs.
public class ProduitIntrouvableException extends RuntimeException {

    public ProduitIntrouvableException() {
        super("Ce produit n'existe pas");
    }
}
