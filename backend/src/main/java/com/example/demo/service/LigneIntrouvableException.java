package com.example.demo.service;

// Ligne du panier introuvable : elle n'existe pas, ou elle est dans le
// panier de quelqu'un d'autre. Les deux cas donnent la même réponse (404),
// pour ne pas révéler qu'un numéro de ligne existe ailleurs.
// Traduite en 404 par GestionnaireErreurs.
public class LigneIntrouvableException extends RuntimeException {

    public LigneIntrouvableException() {
        super("Cette ligne n'est pas dans votre panier");
    }
}
