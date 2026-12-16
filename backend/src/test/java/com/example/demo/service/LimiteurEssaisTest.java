package com.example.demo.service;

import com.example.demo.support.HorlogeReglable;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class LimiteurEssaisTest {

    private final HorlogeReglable horloge = new HorlogeReglable();
    private final LimiteurEssais limiteur = new LimiteurEssais(3, Duration.ofMinutes(15), horloge);

    @Test
    void bloqueAuMaximumAtteint() {
        limiteur.compter("a");
        limiteur.compter("a");
        assertThat(limiteur.depasse("a")).isFalse();

        limiteur.compter("a");
        assertThat(limiteur.depasse("a")).isTrue();
    }

    @Test
    void chaqueCleASonCompteur() {
        limiteur.compter("a");
        limiteur.compter("a");
        limiteur.compter("a");

        assertThat(limiteur.depasse("b")).isFalse();
    }

    @Test
    void repartDeZeroApresLaFenetre() {
        limiteur.compter("a");
        limiteur.compter("a");
        limiteur.compter("a");

        horloge.avancer(Duration.ofMinutes(14));
        assertThat(limiteur.depasse("a")).isTrue();

        horloge.avancer(Duration.ofMinutes(1));
        assertThat(limiteur.depasse("a")).isFalse();
        limiteur.compter("a");
        assertThat(limiteur.depasse("a")).isFalse();
    }

    @Test
    void oublierRemetAZero() {
        limiteur.compter("a");
        limiteur.compter("a");
        limiteur.compter("a");

        limiteur.oublier("a");

        assertThat(limiteur.depasse("a")).isFalse();
    }
}
