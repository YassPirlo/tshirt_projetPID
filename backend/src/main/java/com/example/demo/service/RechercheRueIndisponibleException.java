package com.example.demo.service;

// Photon n'a pas répondu (panne, délai dépassé, réponse illisible).
// Le front n'affiche alors simplement pas de suggestions.
public class RechercheRueIndisponibleException extends RuntimeException {

    public RechercheRueIndisponibleException(Throwable cause) {
        super("Suggestions de rues indisponibles", cause);
    }
}
