package com.example.demo;

import com.example.demo.model.Commande;
import com.example.demo.model.Produit;
import com.example.demo.repository.CommandeRepository;
import com.example.demo.repository.ProduitRepository;
import com.example.demo.session.SessionCommandes;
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
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Étape 6 (US11) de bout en bout : panier -> POST /api/commandes, sur H2
// (produits de donnees-test.sql, localités de localites-test.sql).
// 3 = T-shirt bleu (21,99 €), 1 = T-shirt blanc (19,99 €).
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Sql({"/donnees-test.sql", "/localites-test.sql"})
class CommandeIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CommandeRepository commandeRepository;

    @Autowired
    private ProduitRepository produitRepository;

    private static String commande(String codePostal, String ville, String transporteur) {
        return """
                {"adresseLivraison": {"prenom": "Léa", "nom": "Martin", "email": "lea@face.be",
                  "adresse": "Rue Haute 12", "codePostal": "%s", "ville": "%s", "pays": "BE"},
                 "transporteur": "%s"}
                """.formatted(codePostal, ville, transporteur);
    }

    private static final String VALIDE = commande("4000", "Liège", "BPOST_DOMICILE");

    private void ajouter(MockHttpSession session, int produitId) throws Exception {
        mockMvc.perform(post("/api/panier/lignes")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"produitId\": " + produitId + "}"))
                .andExpect(status().isCreated());
    }

    private ResultActions commander(MockHttpSession session, String corps) throws Exception {
        return mockMvc.perform(post("/api/commandes")
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corps));
    }

    // Visiteur avec 2 bleus et 1 blanc
    private MockHttpSession panierRempli() throws Exception {
        MockHttpSession session = new MockHttpSession();
        ajouter(session, 3);
        ajouter(session, 3);
        ajouter(session, 1);
        return session;
    }

    @Test
    void creeLaCommandeAuFormatDuContrat() throws Exception {
        commander(panierRempli(), VALIDE)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                // "2026-12-08T14:32:00" : à la seconde, sans microsecondes
                .andExpect(jsonPath("$.date").value(
                        matchesPattern("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}")))
                .andExpect(jsonPath("$.statut").value("EN_ATTENTE_PAIEMENT"))
                .andExpect(jsonPath("$.lignes.length()").value(2))
                .andExpect(jsonPath("$.lignes[0].nom").value("T-shirt bleu"))
                .andExpect(jsonPath("$.lignes[0].prixUnitaire").value(21.99))
                .andExpect(jsonPath("$.lignes[0].quantite").value(2))
                .andExpect(jsonPath("$.lignes[0].total").value(43.98))
                .andExpect(jsonPath("$.sousTotal").value(63.97))
                .andExpect(jsonPath("$.transporteur.code").value("BPOST_DOMICILE"))
                .andExpect(jsonPath("$.transporteur.nom").value("bpost à domicile"))
                .andExpect(jsonPath("$.fraisPort").value(4.95))
                .andExpect(jsonPath("$.total").value(68.92))
                .andExpect(jsonPath("$.adresseLivraison.prenom").value("Léa"))
                .andExpect(jsonPath("$.adresseLivraison.ville").value("Liège"))
                .andExpect(jsonPath("$.adresseLivraison.pays").value("BE"))
                .andExpect(jsonPath("$.moyenPaiement").isEmpty())
                // Ni l'id du compte ni la référence Stripe ne sortent
                .andExpect(jsonPath("$.utilisateurId").doesNotExist())
                .andExpect(jsonPath("$.referencePaiement").doesNotExist());
    }

    @Test
    void lePanierResteRempliApresLaCommande() throws Exception {
        MockHttpSession session = panierRempli();
        commander(session, VALIDE).andExpect(status().isCreated());

        mockMvc.perform(get("/api/panier").session(session))
                .andExpect(jsonPath("$.nombreArticles").value(3));
    }

    @Test
    void laCommandeDUnMembreEstRattacheeASonCompte() throws Exception {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        SessionUtilisateur.ouvrir(requete, 7L);
        MockHttpSession membre = (MockHttpSession) requete.getSession(false);
        ajouter(membre, 3);

        commander(membre, VALIDE).andExpect(status().isCreated());

        assertThat(commandeRepository.findByUtilisateurIdOrderByDateDesc(7L)).hasSize(1);
    }

    // Le prix est copié : le changer après coup ne modifie pas la commande
    @Test
    void unPrixModifieEnsuiteNeChangePasLaCommande() throws Exception {
        commander(panierRempli(), VALIDE).andExpect(status().isCreated());
        Produit bleu = produitRepository.findById(3L).orElseThrow();
        ReflectionTestUtils.setField(bleu, "prix", new BigDecimal("99.00"));
        produitRepository.saveAndFlush(bleu);

        Commande commande = commandeRepository.findAll().get(0);
        assertThat(commande.getLignes().get(0).getPrixUnitaire()).isEqualByComparingTo("21.99");
        assertThat(commande.getTotal()).isEqualByComparingTo("68.92");
    }

    @Test
    void unPanierVideRepond400() throws Exception {
        commander(new MockHttpSession(), VALIDE)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Votre panier est vide"));
        assertThat(commandeRepository.count()).isZero();
    }

    @Test
    void unTransporteurInconnuRepond400() throws Exception {
        commander(panierRempli(), commande("4000", "Liège", "DRONE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Mode de livraison inconnu"));
    }

    @Test
    void uneVilleQuiNeCorrespondPasRepond400() throws Exception {
        commander(panierRempli(), commande("4000", "Namur", "RETRAIT"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("La ville ne correspond pas à ce code postal"));
        assertThat(commandeRepository.count()).isZero();
    }

    @Test
    void unChampManquantRepond400() throws Exception {
        commander(panierRempli(), VALIDE.replace("\"email\": \"lea@face.be\",", ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("L'email est obligatoire"));
        commander(panierRempli(), "{\"transporteur\": \"RETRAIT\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("L'adresse de livraison est obligatoire"));
    }

    // ---- Étape 7 : la commande d'un visiteur est retenue dans sa session ----

    @Test
    void laCommandeDUnVisiteurEstRetenueDansSaSession() throws Exception {
        MockHttpSession session = panierRempli();

        MvcResult resultat = commander(session, VALIDE)
                .andExpect(status().isCreated())
                .andReturn();

        Integer id = JsonPath.read(resultat.getResponse().getContentAsString(), "$.id");
        assertThat(SessionCommandes.ids(resultat.getRequest())).containsExactly(id.longValue());
    }

    @Test
    void laCommandeDUnMembreNEstPasMiseEnSession() throws Exception {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        SessionUtilisateur.ouvrir(requete, 7L);
        MockHttpSession membre = (MockHttpSession) requete.getSession(false);
        ajouter(membre, 3);

        MvcResult resultat = commander(membre, VALIDE).andExpect(status().isCreated()).andReturn();

        assertThat(SessionCommandes.ids(resultat.getRequest())).isEmpty();
    }
}
