package com.example.demo.service;

import com.example.demo.model.MoyenPaiement;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Étape 12 (US10) : la passerelle SANS clé Stripe (STRIPE_SECRET_KEY vide,
// par exemple pour un membre de l'équipe qui n'a pas encore créé la sienne).
// Le back doit démarrer et répondre « paiement indisponible » (502), sans
// planter et sans appeler Stripe. Aucun test n'appelle le vrai Stripe :
// avec une clé, ce cas est couvert par les tests où la passerelle est simulée.
class PasserelleStripeTest {

    private final PasserelleStripe sansCle = new PasserelleStripe("");

    @Test
    void sansCleCreerUnPaiementEstIndisponible() {
        assertThatThrownBy(() -> sansCle.creerPaiement(4893L, MoyenPaiement.CARTE_CREDIT, 41L))
                .isInstanceOf(PaiementIndisponibleException.class);
    }

    @Test
    void sansCleRelireUnPaiementEstIndisponible() {
        assertThatThrownBy(() -> sansCle.lirePaiement("pi_123"))
                .isInstanceOf(PaiementIndisponibleException.class);
    }

    // Une clé faite d'espaces compte comme absente
    @Test
    void uneCleBlancheCompteCommeAbsente() {
        assertThatThrownBy(() -> new PasserelleStripe("   ").lirePaiement("pi_123"))
                .isInstanceOf(PaiementIndisponibleException.class);
    }
}
