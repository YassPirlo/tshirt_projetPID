package com.example.demo;

import com.example.demo.repository.PanierRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Étape 5 (US8) de bout en bout : un visiteur remplit son panier, puis
// s'inscrit ou se connecte, et le retrouve. Vrais controllers, vrai BCrypt,
// base H2 (produits de donnees-test.sql, localités de localites-test.sql).
// 3 = T-shirt bleu (21,99 €), 1 = T-shirt blanc (19,99 €).
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Sql({"/donnees-test.sql", "/localites-test.sql"})
class PanierConnexionIntegrationTest {

    private static final String INSCRIPTION = """
            {"email":"lea@face.be","motDePasse":"motdepasse123","nom":"Martin",
             "prenom":"Léa","adresse":"1 rue Haute","codePostal":"4000","ville":"Liège",
             "pays":"BE","cgvAcceptees":true}
            """;
    private static final String CONNEXION =
            "{\"email\":\"lea@face.be\",\"motDePasse\":\"motdepasse123\"}";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PanierRepository panierRepository;

    private void ajouter(MockHttpSession session, int produitId) throws Exception {
        mockMvc.perform(post("/api/panier/lignes")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"produitId\": " + produitId + "}"))
                .andExpect(status().isCreated());
    }

    // Envoie le formulaire et renvoie la NOUVELLE session (l'ancienne est
    // détruite par la connexion), comme le ferait le navigateur avec le
    // nouveau cookie.
    private MockHttpSession envoyer(String route, String corps, MockHttpSession session)
            throws Exception {
        MvcResult resultat = mockMvc.perform(post(route)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corps))
                .andReturn();
        assertThat(resultat.getResponse().getStatus()).isBetween(200, 201);
        return (MockHttpSession) resultat.getRequest().getSession(false);
    }

    @Test
    void lePanierDuVisiteurSuitLInscription() throws Exception {
        MockHttpSession visiteur = new MockHttpSession();
        ajouter(visiteur, 3);
        ajouter(visiteur, 3);

        MockHttpSession membre = envoyer("/api/inscription", INSCRIPTION, visiteur);

        mockMvc.perform(get("/api/panier").session(membre))
                .andExpect(jsonPath("$.lignes.length()").value(1))
                .andExpect(jsonPath("$.lignes[0].quantite").value(2))
                .andExpect(jsonPath("$.total").value(43.98));
        assertThat(panierRepository.count()).isEqualTo(1);
    }

    @Test
    void laConnexionFusionneAvecLePanierDejaEnregistre() throws Exception {
        // Visite précédente : Léa s'inscrit et met 1 t-shirt bleu
        MockHttpSession premiereVisite =
                envoyer("/api/inscription", INSCRIPTION, new MockHttpSession());
        ajouter(premiereVisite, 3);
        mockMvc.perform(post("/api/deconnexion").session(premiereVisite));

        // Aujourd'hui, sans être connectée : 2 bleus et 1 blanc
        MockHttpSession visiteur = new MockHttpSession();
        ajouter(visiteur, 3);
        ajouter(visiteur, 3);
        ajouter(visiteur, 1);

        MockHttpSession connectee = envoyer("/api/connexion", CONNEXION, visiteur);

        mockMvc.perform(get("/api/panier").session(connectee))
                .andExpect(jsonPath("$.lignes.length()").value(2))
                .andExpect(jsonPath("$.lignes[?(@.produitId == 3)].quantite").value(3))
                .andExpect(jsonPath("$.lignes[?(@.produitId == 1)].quantite").value(1))
                .andExpect(jsonPath("$.nombreArticles").value(4))
                // 3 × 21,99 + 19,99
                .andExpect(jsonPath("$.total").value(85.96));
        // Le panier du visiteur a été supprimé : il ne reste que celui de Léa
        assertThat(panierRepository.count()).isEqualTo(1);
    }

    @Test
    void uneConnexionRefuseeLaisseLePanierAuVisiteur() throws Exception {
        envoyer("/api/inscription", INSCRIPTION, new MockHttpSession());
        MockHttpSession visiteur = new MockHttpSession();
        ajouter(visiteur, 3);

        mockMvc.perform(post("/api/connexion")
                        .session(visiteur)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CONNEXION.replace("motdepasse123", "mauvais12345")))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/panier").session(visiteur))
                .andExpect(jsonPath("$.lignes[0].quantite").value(1));
    }
}
