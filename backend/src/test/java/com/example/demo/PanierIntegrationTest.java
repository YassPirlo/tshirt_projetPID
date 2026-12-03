package com.example.demo;

import com.example.demo.model.LignePanier;
import com.example.demo.repository.PanierRepository;
import com.example.demo.session.SessionUtilisateur;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Panier de bout en bout (étape 3, US9) : controller, service, repository
// et base H2 remplie par donnees-test.sql (3 = T-shirt bleu, 21,99 €).
// Loïc complète ce fichier en semaine 2 (modifier, retirer).
// @Transactional : tout est annulé à la fin de chaque test.
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Sql("/donnees-test.sql")
class PanierIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PanierRepository panierRepository;

    private ResultActions ajouter(MockHttpSession session, Object produitId) throws Exception {
        return mockMvc.perform(post("/api/panier/lignes")
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"produitId\": " + produitId + "}"));
    }

    // La session d'un membre connecté, comme la laisse la connexion (US4).
    // Sur H2, panier.utilisateur_id n'a pas de clé étrangère : un id fictif suffit.
    private static MockHttpSession sessionMembre(Long id) {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        SessionUtilisateur.ouvrir(requete, id);
        return (MockHttpSession) requete.getSession(false);
    }

    @Test
    void sansPanierLaLectureRenvoieUnPanierVideSansCreerDeSession() throws Exception {
        MvcResult resultat = mockMvc.perform(get("/api/panier"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes").isEmpty())
                .andExpect(jsonPath("$.nombreArticles").value(0))
                .andExpect(jsonPath("$.total").value(0))
                .andReturn();

        assertThat(resultat.getRequest().getSession(false)).isNull();
        assertThat(panierRepository.count()).isZero();
    }

    @Test
    void unVisiteurAjouteDeuxFoisLeMemeProduit() throws Exception {
        MockHttpSession session = new MockHttpSession();

        ajouter(session, 3)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lignes.length()").value(1))
                .andExpect(jsonPath("$.lignes[0].id").isNumber())
                .andExpect(jsonPath("$.lignes[0].produitId").value(3))
                .andExpect(jsonPath("$.lignes[0].categorieId").value(1))
                .andExpect(jsonPath("$.lignes[0].nom").value("T-shirt bleu"))
                .andExpect(jsonPath("$.lignes[0].imageUrl").value("/images/tshirt-bleu.svg"))
                .andExpect(jsonPath("$.lignes[0].prixUnitaire").value(21.99))
                .andExpect(jsonPath("$.lignes[0].quantite").value(1));

        // Deuxième clic : même ligne, quantité 2, prix relus en base
        ajouter(session, 3)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lignes.length()").value(1))
                .andExpect(jsonPath("$.lignes[0].quantite").value(2))
                .andExpect(jsonPath("$.lignes[0].total").value(43.98))
                .andExpect(jsonPath("$.nombreArticles").value(2))
                .andExpect(jsonPath("$.total").value(43.98));

        // Le panier est retrouvé grâce à la session
        mockMvc.perform(get("/api/panier").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombreArticles").value(2));
    }

    @Test
    void deuxProduitsDifferentsDonnentDeuxLignesEtUnTotal() throws Exception {
        MockHttpSession session = new MockHttpSession();

        ajouter(session, 3);
        ajouter(session, 1)
                .andExpect(jsonPath("$.lignes.length()").value(2))
                .andExpect(jsonPath("$.nombreArticles").value(2))
                // 21,99 + 19,99
                .andExpect(jsonPath("$.total").value(41.98));
    }

    @Test
    void unVisiteurNeVoitPasLePanierDUnAutre() throws Exception {
        ajouter(new MockHttpSession(), 3);

        mockMvc.perform(get("/api/panier").session(new MockHttpSession()))
                .andExpect(jsonPath("$.lignes").isEmpty());
    }

    @Test
    void unMembreRetrouveSonPanierDansUneAutreSession() throws Exception {
        ajouter(sessionMembre(7L), 3).andExpect(status().isCreated());

        // Nouvelle connexion (autre navigateur) : même panier
        mockMvc.perform(get("/api/panier").session(sessionMembre(7L)))
                .andExpect(jsonPath("$.lignes[0].nom").value("T-shirt bleu"));
        assertThat(panierRepository.findByUtilisateurId(7L)).isPresent();
    }

    @Test
    void unProduitInconnuRepond404SansCreerDePanier() throws Exception {
        ajouter(new MockHttpSession(), 999)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Ce produit n'existe pas"));

        assertThat(panierRepository.count()).isZero();
    }

    @Test
    void unAjoutSansProduitRepond400() throws Exception {
        mockMvc.perform(post("/api/panier/lignes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Le produit est obligatoire"));
    }

    @Test
    void auDelaDe99LAjoutEstRefuse() throws Exception {
        MockHttpSession session = new MockHttpSession();
        ajouter(session, 3);
        // On place la ligne à 99 directement en base plutôt que 98 appels
        panierRepository.findAll().get(0).getLignes().get(0)
                .setQuantite(LignePanier.QUANTITE_MAX);

        ajouter(session, 3)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("La quantité doit être comprise entre 1 et 99"));
    }
}
