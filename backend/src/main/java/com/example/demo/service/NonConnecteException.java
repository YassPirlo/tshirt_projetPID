package com.example.demo.service;

// Sprint 3 (US11) : commander, payer ou relire une commande demande un
// compte connecté. Un visiteur reçoit 401 (GestionnaireErreurs) et le front
// l'envoie vers la page de connexion.
public class NonConnecteException extends RuntimeException {
}
