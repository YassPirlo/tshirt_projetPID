package com.example.demo.service;

// Sprint 3, paiement (US10). Commande inexistante, ou passée par quelqu'un d'autre (404).
// Même réponse dans les deux cas : ne pas révéler qu'un numéro existe.
public class CommandeIntrouvableException extends RuntimeException {
}
