package com.example.demo.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// Étape 9 (US10) : les six moyens de la page Paiement.
class MoyenPaiementTest {

    @Test
    void retrouveUnMoyenParSonCode() {
        assertThat(MoyenPaiement.depuisCode("BANCONTACT")).contains(MoyenPaiement.BANCONTACT);
        assertThat(MoyenPaiement.depuisCode("CARTE_DEBIT")).contains(MoyenPaiement.CARTE_DEBIT);
    }

    @Test
    void unCodeInconnuOuAbsentNeDonneRien() {
        assertThat(MoyenPaiement.depuisCode("BITCOIN")).isEmpty();
        assertThat(MoyenPaiement.depuisCode("bancontact")).isEmpty();
        assertThat(MoyenPaiement.depuisCode(null)).isEmpty();
    }

    // Seuls la carte et Bancontact passent par Stripe ; les autres sont simulés
    @Test
    void seulsCarteEtBancontactPassentParStripe() {
        assertThat(MoyenPaiement.values())
                .filteredOn(MoyenPaiement::isViaStripe)
                .containsExactly(MoyenPaiement.CARTE_CREDIT, MoyenPaiement.CARTE_DEBIT,
                        MoyenPaiement.BANCONTACT);
    }
}
