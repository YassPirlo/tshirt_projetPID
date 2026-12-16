package com.example.demo.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

// Compte des essais par clé (un email, une adresse IP) sur une fenêtre de
// temps, en mémoire. Sert à freiner les attaques qui essaient beaucoup de
// mots de passe, et les abus de /api/rues.
//
// La fenêtre démarre au premier essai : après « duree », le compteur repart
// de zéro. Comme les sessions, les compteurs sont perdus au redémarrage du
// back ; c'est suffisant pour le projet.
public class LimiteurEssais {

    // Au-delà, on fait le ménage des compteurs expirés pour borner la mémoire
    private static final int CLES_AVANT_MENAGE = 10_000;

    private final int maximum;
    private final Duration duree;
    private final Clock horloge;
    private final ConcurrentHashMap<String, Compteur> compteurs = new ConcurrentHashMap<>();

    private record Compteur(int nombre, Instant debut) {}

    public LimiteurEssais(int maximum, Duration duree, Clock horloge) {
        this.maximum = maximum;
        this.duree = duree;
        this.horloge = horloge;
    }

    public Duration duree() {
        return duree;
    }

    // Vrai si la clé a déjà atteint le maximum dans la fenêtre en cours
    public boolean depasse(String cle) {
        Compteur c = compteurs.get(cle);
        return c != null && !expire(c) && c.nombre() >= maximum;
    }

    // Ajoute un essai pour cette clé
    public void compter(String cle) {
        compteurs.compute(cle, (k, c) -> c == null || expire(c)
                ? new Compteur(1, horloge.instant())
                : new Compteur(c.nombre() + 1, c.debut()));
        if (compteurs.size() > CLES_AVANT_MENAGE) {
            compteurs.values().removeIf(this::expire);
        }
    }

    // Remet la clé à zéro (connexion réussie)
    public void oublier(String cle) {
        compteurs.remove(cle);
    }

    private boolean expire(Compteur c) {
        return !horloge.instant().isBefore(c.debut().plus(duree));
    }
}
