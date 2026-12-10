package com.example.demo;

import com.example.demo.model.LignePanier;
import com.example.demo.repository.PanierRepository;
import com.example.demo.session.SessionUtilisateur;

import com.jayway.jsonpath.JsonPath;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Panier de bout en bout (étape 3, US9) : controller, service, repository
// et base H2 remplie par donnees-test.sql (3 = T-shirt bleu, 21,99 €).
// Étape 4 (US8) : modifier la quantité et retirer une ligne.
// Loïc complète ce fichier en semaine 2.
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

    // ---- Étape 4 : modifier la quantité, retirer une ligne ----

    // Ajoute le produit et renvoie l'id de la ligne créée
    private Integer ajouterEtLireLaLigne(MockHttpSession session, int produitId) throws Exception {
        String json = ajouter(session, produitId).andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.lignes[-1].id");
    }

    private ResultActions modifier(MockHttpSession session, Object ligneId, String corps)
            throws Exception {
        return mockMvc.perform(patch("/api/panier/lignes/" + ligneId)
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corps));
    }

    @Test
    void modifieLaQuantiteDUneLigne() throws Exception {
        MockHttpSession session = new MockHttpSession();
        Integer ligne = ajouterEtLireLaLigne(session, 3);

        modifier(session, ligne, "{\"quantite\": 5}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes[0].quantite").value(5))
                .andExpect(jsonPath("$.lignes[0].total").value(109.95))
                .andExpect(jsonPath("$.nombreArticles").value(5))
                .andExpect(jsonPath("$.total").value(109.95));
    }

    @Test
    void refuseUneQuantiteHorsDe1A99() throws Exception {
        MockHttpSession session = new MockHttpSession();
        Integer ligne = ajouterEtLireLaLigne(session, 3);

        for (int quantite : new int[] {0, -1, 100}) {
            modifier(session, ligne, "{\"quantite\": " + quantite + "}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message")
                            .value("La quantité doit être comprise entre 1 et 99"));
        }
        modifier(session, ligne, "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("La quantité est obligatoire"));

        // Rien n'a changé
        mockMvc.perform(get("/api/panier").session(session))
                .andExpect(jsonPath("$.lignes[0].quantite").value(1));
    }

    // Semaine 2 (Loïc) : 1 et 99 sont les bornes, elles sont acceptées
    @Test
    void accepteLesQuantites1Et99() throws Exception {
        MockHttpSession session = new MockHttpSession();
        Integer ligne = ajouterEtLireLaLigne(session, 3);

        modifier(session, ligne, "{\"quantite\": 99}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes[0].quantite").value(99))
                .andExpect(jsonPath("$.nombreArticles").value(99));

        modifier(session, ligne, "{\"quantite\": 1}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes[0].quantite").value(1))
                .andExpect(jsonPath("$.total").value(21.99));
    }

    // Semaine 2 (Loïc) : le panier modifié est bien enregistré, pas
    // seulement renvoyé : une nouvelle lecture donne la même chose
    @Test
    void laQuantiteModifieeEstEnregistree() throws Exception {
        MockHttpSession session = new MockHttpSession();
        Integer ligne = ajouterEtLireLaLigne(session, 3);

        modifier(session, ligne, "{\"quantite\": 4}").andExpect(status().isOk());

        mockMvc.perform(get("/api/panier").session(session))
                .andExpect(jsonPath("$.lignes[0].quantite").value(4))
                .andExpect(jsonPath("$.nombreArticles").value(4))
                .andExpect(jsonPath("$.total").value(87.96));
    }

    @Test
    void retireUneLigne() throws Exception {
        MockHttpSession session = new MockHttpSession();
        Integer bleu = ajouterEtLireLaLigne(session, 3);
        ajouter(session, 1);

        mockMvc.perform(delete("/api/panier/lignes/" + bleu).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes.length()").value(1))
                .andExpect(jsonPath("$.lignes[0].nom").value("T-shirt blanc"))
                .andExpect(jsonPath("$.total").value(19.99));
    }

    @Test
    void retirerLaDerniereLigneDonneUnPanierVide() throws Exception {
        MockHttpSession session = new MockHttpSession();
        Integer ligne = ajouterEtLireLaLigne(session, 3);

        mockMvc.perform(delete("/api/panier/lignes/" + ligne).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes").isEmpty())
                .andExpect(jsonPath("$.nombreArticles").value(0))
                .andExpect(jsonPath("$.total").value(0));
    }

    // Sécurité : B devine le numéro de ligne de A. Il reçoit 404, comme
    // pour une ligne qui n'existe pas, et le panier de A ne bouge pas.
    @Test
    void personneNeTouchAuPanierDUnAutre() throws Exception {
        MockHttpSession sessionA = new MockHttpSession();
        Integer ligneDeA = ajouterEtLireLaLigne(sessionA, 3);
        MockHttpSession sessionB = new MockHttpSession();
        ajouter(sessionB, 1);

        modifier(sessionB, ligneDeA, "{\"quantite\": 50}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Cette ligne n'est pas dans votre panier"));
        mockMvc.perform(delete("/api/panier/lignes/" + ligneDeA).session(sessionB))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/panier").session(sessionA))
                .andExpect(jsonPath("$.lignes.length()").value(1))
                .andExpect(jsonPath("$.lignes[0].quantite").value(1));
    }

    @Test
    void sansPanierToutesLesLignesSontIntrouvables() throws Exception {
        modifier(new MockHttpSession(), 1, "{\"quantite\": 2}")
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/panier/lignes/1"))
                .andExpect(status().isNotFound());
    }

    @Test
    void uneLigneInexistanteRepond404() throws Exception {
        MockHttpSession session = new MockHttpSession();
        ajouter(session, 3);

        mockMvc.perform(delete("/api/panier/lignes/999999").session(session))
                .andExpect(status().isNotFound());
    }
}
