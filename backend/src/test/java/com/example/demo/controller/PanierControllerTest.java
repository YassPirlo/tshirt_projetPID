package com.example.demo.controller;

import com.example.demo.model.Categorie;
import com.example.demo.model.LignePanier;
import com.example.demo.model.Panier;
import com.example.demo.model.Produit;
import com.example.demo.service.LigneIntrouvableException;
import com.example.demo.service.PanierService;
import com.example.demo.service.ProduitIntrouvableException;
import com.example.demo.service.QuantiteInvalideException;
import com.example.demo.session.SessionPanier;
import com.example.demo.session.SessionUtilisateur;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Panier (US8, US9) : test du controller seul, sur le modèle de
// ProfilControllerTest. Pas de base de données : PanierService est simulé.
// On vérifie ce qui est propre au controller :
//  - le panier est choisi par la SESSION (membre ou visiteur), jamais par
//    un id envoyé par le client ;
//  - le format JSON de la réponse (le contrat avec le front) ;
//  - les codes HTTP : 201 à l'ajout, 400 et 404 avec un {"message"}.
@WebMvcTest(PanierController.class)
class PanierControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PanierService panierService;

    // La session d'un membre connecté, comme la laisse la connexion (US4)
    private static MockHttpSession sessionMembre(Long id) {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        SessionUtilisateur.ouvrir(requete, id);
        return (MockHttpSession) requete.getSession(false);
    }

    // La session d'un visiteur qui a déjà un panier (le n° 5)
    private static MockHttpSession sessionVisiteurAvecPanier5() {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        SessionPanier.memoriser(requete, 5L);
        return (MockHttpSession) requete.getSession(false);
    }

    // Le panier n° 5 avec une ligne (n° 12) : 2 × T-shirt bleu à 21,99 €
    private static Panier panierAvecDeuxTshirtsBleus() {
        Categorie categorie = new Categorie("T-shirts classiques");
        ReflectionTestUtils.setField(categorie, "id", 1L);

        Produit produit = new Produit();
        ReflectionTestUtils.setField(produit, "id", 3L);
        produit.setNom("T-shirt bleu");
        produit.setPrix(new BigDecimal("21.99"));
        produit.setImageUrl("/images/tshirt-bleu.svg");
        produit.setCategorie(categorie);

        Panier panier = new Panier(null);
        ReflectionTestUtils.setField(panier, "id", 5L);
        LignePanier ligne = new LignePanier(panier, produit, 2);
        ReflectionTestUtils.setField(ligne, "id", 12L);
        panier.getLignes().add(ligne);
        return panier;
    }

    // ---- GET /api/panier ----

    // Appelé à chaque chargement du site, par tous les visiteurs
    @Test
    void sansPanierRenvoieUnPanierVideSansCreerDeSession() throws Exception {
        when(panierService.trouver(null, null)).thenReturn(Optional.empty());

        MvcResult resultat = mockMvc.perform(get("/api/panier"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes").isEmpty())
                .andExpect(jsonPath("$.nombreArticles").value(0))
                .andExpect(jsonPath("$.total").value(0))
                .andReturn();

        assertThat(resultat.getRequest().getSession(false)).isNull();
    }

    // Le contrat avec le front (apiPanier.ts) : tous les champs, avec les
    // totaux calculés par le serveur
    @Test
    void renvoieLePanierDuMembreAuFormatDuContrat() throws Exception {
        when(panierService.trouver(7L, null))
                .thenReturn(Optional.of(panierAvecDeuxTshirtsBleus()));

        mockMvc.perform(get("/api/panier").session(sessionMembre(7L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes.length()").value(1))
                .andExpect(jsonPath("$.lignes[0].id").value(12))
                .andExpect(jsonPath("$.lignes[0].produitId").value(3))
                .andExpect(jsonPath("$.lignes[0].categorieId").value(1))
                .andExpect(jsonPath("$.lignes[0].nom").value("T-shirt bleu"))
                .andExpect(jsonPath("$.lignes[0].imageUrl").value("/images/tshirt-bleu.svg"))
                .andExpect(jsonPath("$.lignes[0].prixUnitaire").value(21.99))
                .andExpect(jsonPath("$.lignes[0].quantite").value(2))
                .andExpect(jsonPath("$.lignes[0].total").value(43.98))
                .andExpect(jsonPath("$.nombreArticles").value(2))
                .andExpect(jsonPath("$.total").value(43.98));
    }

    @Test
    void unVisiteurLitLePanierGardeDansSaSession() throws Exception {
        when(panierService.trouver(null, 5L))
                .thenReturn(Optional.of(panierAvecDeuxTshirtsBleus()));

        mockMvc.perform(get("/api/panier").session(sessionVisiteurAvecPanier5()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombreArticles").value(2));
    }

    // ---- POST /api/panier/lignes ----

    // Un visiteur : son panier est retenu dans la session, sinon il le
    // perdrait dès l'appel suivant
    @Test
    void unVisiteurAjouteUnProduitEtSonPanierEstGardeEnSession() throws Exception {
        when(panierService.ajouter(null, null, 3L)).thenReturn(panierAvecDeuxTshirtsBleus());

        MvcResult resultat = mockMvc.perform(post("/api/panier/lignes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"produitId\": 3}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lignes[0].nom").value("T-shirt bleu"))
                .andReturn();

        assertThat(SessionPanier.idPanier(resultat.getRequest())).contains(5L);
    }

    // Un membre : le panier est celui de son compte, rien à garder en session
    @Test
    void unMembreAjouteUnProduitDansLePanierDeSonCompte() throws Exception {
        when(panierService.ajouter(7L, null, 3L)).thenReturn(panierAvecDeuxTshirtsBleus());
        MockHttpSession session = sessionMembre(7L);

        MvcResult resultat = mockMvc.perform(post("/api/panier/lignes")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"produitId\": 3}"))
                .andExpect(status().isCreated())
                .andReturn();

        verify(panierService).ajouter(7L, null, 3L);
        assertThat(SessionPanier.idPanier(resultat.getRequest())).isEmpty();
    }

    @Test
    void unAjoutSansProduitRepond400SansAppelerLeService() throws Exception {
        mockMvc.perform(post("/api/panier/lignes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Le produit est obligatoire"));

        verify(panierService, never()).ajouter(any(), any(), any());
    }

    @Test
    void unProduitInconnuRepond404() throws Exception {
        when(panierService.ajouter(null, null, 999L))
                .thenThrow(new ProduitIntrouvableException());

        mockMvc.perform(post("/api/panier/lignes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"produitId\": 999}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Ce produit n'existe pas"));
    }

    // ---- PATCH /api/panier/lignes/{id} ----

    // Le panier vient de la session du visiteur (5), la ligne de l'adresse
    @Test
    void modifieLaQuantiteDansLePanierDeLaSession() throws Exception {
        when(panierService.modifierQuantite(null, 5L, 12L, 2))
                .thenReturn(panierAvecDeuxTshirtsBleus());

        mockMvc.perform(patch("/api/panier/lignes/12")
                        .session(sessionVisiteurAvecPanier5())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantite\": 2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes[0].quantite").value(2))
                .andExpect(jsonPath("$.total").value(43.98));

        verify(panierService).modifierQuantite(null, 5L, 12L, 2);
    }

    @Test
    void uneModificationSansQuantiteRepond400SansAppelerLeService() throws Exception {
        mockMvc.perform(patch("/api/panier/lignes/12")
                        .session(sessionVisiteurAvecPanier5())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("La quantité est obligatoire"));

        verify(panierService, never()).modifierQuantite(any(), any(), any(), anyInt());
    }

    @Test
    void uneQuantiteHorsDe1A99Repond400() throws Exception {
        when(panierService.modifierQuantite(isNull(), eq(5L), eq(12L), eq(100)))
                .thenThrow(new QuantiteInvalideException());

        mockMvc.perform(patch("/api/panier/lignes/12")
                        .session(sessionVisiteurAvecPanier5())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantite\": 100}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("La quantité doit être comprise entre 1 et 99"));
    }

    // ---- DELETE /api/panier/lignes/{id} ----

    @Test
    void retireUneLigneEtRenvoieLePanierAJour() throws Exception {
        Panier vide = new Panier(7L);
        ReflectionTestUtils.setField(vide, "id", 5L);
        when(panierService.retirer(7L, null, 12L)).thenReturn(vide);

        // 200 et non 204 : le front a besoin du nouveau total
        mockMvc.perform(delete("/api/panier/lignes/12").session(sessionMembre(7L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes").isEmpty())
                .andExpect(jsonPath("$.nombreArticles").value(0))
                .andExpect(jsonPath("$.total").value(0));
    }

    // Sécurité : la ligne d'un autre panier répond 404, comme une ligne
    // qui n'existe pas (on ne révèle pas qu'elle existe ailleurs)
    @Test
    void laLigneDUnAutrePanierRepond404() throws Exception {
        when(panierService.retirer(7L, null, 40L))
                .thenThrow(new LigneIntrouvableException());

        mockMvc.perform(delete("/api/panier/lignes/40").session(sessionMembre(7L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message")
                        .value("Cette ligne n'est pas dans votre panier"));
    }
}
