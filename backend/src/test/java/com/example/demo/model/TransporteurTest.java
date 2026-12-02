package com.example.demo.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

// Les frais de port font partie du contrat de l'équipe (onglet « Règles
// communes ») : ce test casse si quelqu'un les change par erreur.
class TransporteurTest {

    @Test
    void lesTroisTransporteursDuContratAvecLeursFrais() {
        assertEquals(3, Transporteur.values().length);
        assertEquals(new BigDecimal("4.95"), Transporteur.BPOST_DOMICILE.getFrais());
        assertEquals(new BigDecimal("3.50"), Transporteur.POINT_RELAIS.getFrais());
        assertEquals(0, BigDecimal.ZERO.compareTo(Transporteur.RETRAIT.getFrais()));
    }

    @Test
    void leCodeEstLeNomDeLaConstante() {
        // C'est ce code que le front renvoie dans POST /api/commandes
        assertEquals("BPOST_DOMICILE", Transporteur.BPOST_DOMICILE.getCode());
        assertEquals(Transporteur.POINT_RELAIS, Transporteur.valueOf("POINT_RELAIS"));
    }
}
