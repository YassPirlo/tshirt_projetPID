package com.example.demo.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Test du controller seul : pas de base de données, pas de service. La
// liste vient de l'enum Transporteur, rien à simuler.
@WebMvcTest(LivraisonController.class)
class LivraisonControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void renvoieLesTroisTransporteursAvecLeursFrais() throws Exception {
        mockMvc.perform(get("/api/livraison/transporteurs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].code").value("BPOST_DOMICILE"))
                .andExpect(jsonPath("$[0].nom").value("bpost à domicile"))
                .andExpect(jsonPath("$[0].frais").value(4.95))
                .andExpect(jsonPath("$[0].delai").value("2 à 3 jours ouvrables"))
                .andExpect(jsonPath("$[1].code").value("POINT_RELAIS"))
                .andExpect(jsonPath("$[1].nom").value("Point relais bpost"))
                .andExpect(jsonPath("$[1].frais").value(3.5))
                .andExpect(jsonPath("$[1].delai").value("2 à 4 jours ouvrables"))
                .andExpect(jsonPath("$[2].code").value("RETRAIT"))
                .andExpect(jsonPath("$[2].nom").value("Retrait en magasin"))
                .andExpect(jsonPath("$[2].frais").value(0.0))
                .andExpect(jsonPath("$[2].delai").value("dès le lendemain"));
    }

    // Route publique et sans état : consulter les transporteurs ne doit pas
    // créer de session, donc pas de cookie envoyé aux visiteurs.
    @Test
    void ouvreAucuneSession() throws Exception {
        MvcResult resultat = mockMvc.perform(get("/api/livraison/transporteurs"))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(resultat.getRequest().getSession(false)).isNull();
    }
}