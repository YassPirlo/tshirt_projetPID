package com.example.demo.service;

// Code de transporteur qui n'est pas dans l'enum Transporteur.
// Traduite en 400 par GestionnaireErreurs.
public class TransporteurInconnuException extends RuntimeException {

    public TransporteurInconnuException() {
        super("Mode de livraison inconnu");
    }
}
