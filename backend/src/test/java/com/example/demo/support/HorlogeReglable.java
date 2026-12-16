package com.example.demo.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

// Horloge de test qu'on avance à la main, pour vérifier ce qui se passe
// après 15 minutes sans attendre 15 minutes.
public class HorlogeReglable extends Clock {

    private Instant maintenant = Instant.parse("2026-12-17T10:00:00Z");

    public void avancer(Duration duree) {
        maintenant = maintenant.plus(duree);
    }

    @Override
    public Instant instant() {
        return maintenant;
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }
}
