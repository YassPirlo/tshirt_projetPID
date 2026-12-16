package com.example.demo.service;

import java.time.Duration;

// Trop d'essais en peu de temps : 429 Too Many Requests, avec l'en-tête
// Retry-After (voir GestionnaireErreurs).
public class TropDEssaisException extends RuntimeException {

    private final Duration attente;

    public TropDEssaisException(String message, Duration attente) {
        super(message);
        this.attente = attente;
    }

    public Duration attente() {
        return attente;
    }
}
