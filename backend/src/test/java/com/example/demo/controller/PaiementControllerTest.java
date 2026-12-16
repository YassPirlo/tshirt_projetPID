package com.example.demo.controller;

import com.example.demo.model.Commande;
import com.example.demo.model.StatutCommande;
import com.example.demo.model.Transporteur;
import com.example.demo.service.CommandeIntrouvableException;
import com.example.demo.service.CommandeNonPayableException;
import com.example.demo.service.MoyenPaiementInconnuException;
import com.example.demo.service.PaiementIndisponibleException;
import com.example.demo.service.PaiementNonAboutiException;
import com.example.demo.service.PaiementService;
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
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Étape 12 (US10) : test du controller du paiement seul, sur le modèle de
// PanierControllerTest. PaiementService est simulé. On vérifie ce qui est
// propre au controller :
//  - le compte vient de la SESSION, jamais de ce que le client envoie ;
//  - un visiteur reçoit 401 sans que le service soit appelé ;
//  - le format JSON des réponses ;
//  - les codes HTTP et les messages d'erreur.
@WebMvcTest(PaiementController.class)
class PaiementControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PaiementService paiementService;

    // Commande n° 41, 48,93 €, dans l'état donné
    private static Commande commande(StatutCommande statut, String moyen) {
        Commande commande = new Commande(7L, "Léa", "Martin", "lea@face.be", "Rue Haute 12",
                "4000", "Liège", "BE", Transporteur.BPOST_DOMICILE);
        ReflectionTestUtils.setField(commande, "id", 41L);
        ReflectionTestUtils.setField(commande, "sousTotal", new BigDecimal("43.98"));
        ReflectionTestUtils.setField(commande, "fraisPort", new BigDecimal("4.95"));
        ReflectionTestUtils.setField(commande, "total", new BigDecimal("48.93"));
        commande.setStatut(statut);
        commande.setMoyenPaiement(moyen);
        commande.setReferencePaiement("pi_secret_cote_serveur");
        return commande;
    }

    // Visiteur avec un panier n° 5 en session, mais sans compte
    private static MockHttpSession sessionVisiteur() {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        SessionPanier.memoriser(requete, 5L);
        return (MockHttpSession) requete.getSession(false);
    }

    private static MockHttpSession sessionMembre(Long id) {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        SessionUtilisateur.ouvrir(requete, id);
        return (MockHttpSession) requete.getSession(false);
    }

    private ResultActions payer(MockHttpSession session, String corps) throws Exception {
        return mockMvc.perform(post("/api/commandes/41/paiement")
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corps));
    }

    private ResultActions confirmer(MockHttpSession session) throws Exception {
        return mockMvc.perform(post("/api/commandes/41/paiement/confirmation").session(session));
    }

    // ---- POST /api/commandes/{id}/paiement ----

    @Test
    void unMembrePaieParCarte() throws Exception {
        when(paiementService.payer(41L, "CARTE_CREDIT", 7L))
                .thenReturn(new PaiementService.Resultat(
                        commande(StatutCommande.EN_ATTENTE_PAIEMENT, "CARTE_CREDIT"), "pi_1_secret_2"));

        payer(sessionMembre(7L), "{\"moyen\": \"CARTE_CREDIT\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clientSecret").value("pi_1_secret_2"))
                .andExpect(jsonPath("$.commande.id").value(41))
                .andExpect(jsonPath("$.commande.total").value(48.93))
                .andExpect(jsonPath("$.commande.statut").value("EN_ATTENTE_PAIEMENT"))
                // La référence Stripe reste côté serveur
                .andExpect(jsonPath("$.commande.referencePaiement").doesNotExist());
    }

    // Un visiteur, même avec un panier, doit se connecter pour payer
    @Test
    void unVisiteurRecoit401() throws Exception {
        payer(sessionVisiteur(), "{\"moyen\": \"CARTE_CREDIT\"}")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Vous n'êtes pas connecté"));
        confirmer(sessionVisiteur())
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(paiementService);
    }

    @Test
    void unMembrePaieAvecSonCompte() throws Exception {
        when(paiementService.payer(anyLong(), anyString(), anyLong()))
                .thenReturn(new PaiementService.Resultat(commande(StatutCommande.PAYEE, "PAYPAL"), null));

        payer(sessionMembre(7L), "{\"moyen\": \"PAYPAL\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clientSecret").isEmpty())
                .andExpect(jsonPath("$.commande.statut").value("PAYEE"));

        verify(paiementService).payer(41L, "PAYPAL", 7L);
    }

    // Des ids glissés dans le corps sont ignorés : seule la session compte
    @Test
    void ignoreLesIdsEnvoyesParLeClient() throws Exception {
        when(paiementService.payer(anyLong(), anyString(), anyLong()))
                .thenReturn(new PaiementService.Resultat(commande(StatutCommande.PAYEE, "VIREMENT"), null));

        payer(sessionMembre(3L),
                "{\"moyen\": \"VIREMENT\", \"utilisateurId\": 7, \"idPanier\": 5, \"montant\": 1}")
                .andExpect(status().isOk());

        verify(paiementService).payer(41L, "VIREMENT", 3L);
    }

    @Test
    void unMoyenAbsentRepond400SansAppelerLeService() throws Exception {
        payer(sessionMembre(7L), "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Choisissez un moyen de paiement"));
        payer(sessionMembre(7L), "{\"moyen\": \"  \"}")
                .andExpect(status().isBadRequest());
        verifyNoInteractions(paiementService);
    }

    @Test
    void traduitLesErreursDuServiceEnCodesHttp() throws Exception {
        when(paiementService.payer(anyLong(), eq("BITCOIN"), anyLong()))
                .thenThrow(new MoyenPaiementInconnuException());
        when(paiementService.payer(anyLong(), eq("PAYPAL"), anyLong()))
                .thenThrow(new CommandeIntrouvableException());
        when(paiementService.payer(anyLong(), eq("VIREMENT"), anyLong()))
                .thenThrow(new CommandeNonPayableException());
        when(paiementService.payer(anyLong(), eq("BANCONTACT"), anyLong()))
                .thenThrow(new PaiementIndisponibleException());

        payer(sessionMembre(7L), "{\"moyen\": \"BITCOIN\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Moyen de paiement inconnu"));
        payer(sessionMembre(7L), "{\"moyen\": \"PAYPAL\"}").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Cette commande n'existe pas"));
        payer(sessionMembre(7L), "{\"moyen\": \"VIREMENT\"}").andExpect(status().isConflict());
        payer(sessionMembre(7L), "{\"moyen\": \"BANCONTACT\"}").andExpect(status().isBadGateway());
    }

    @Test
    void unIdDeCommandeQuiNEstPasUnNombreRepond400() throws Exception {
        mockMvc.perform(post("/api/commandes/abc/paiement")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moyen\": \"PAYPAL\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(paiementService);
    }

    // ---- POST /api/commandes/{id}/paiement/confirmation ----

    @Test
    void confirmeAvecLaSessionEtRenvoieLaCommande() throws Exception {
        when(paiementService.confirmer(anyLong(), anyLong()))
                .thenReturn(commande(StatutCommande.PAYEE, "BANCONTACT"));

        confirmer(sessionMembre(7L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(41))
                .andExpect(jsonPath("$.statut").value("PAYEE"))
                .andExpect(jsonPath("$.moyenPaiement").value("BANCONTACT"))
                .andExpect(jsonPath("$.referencePaiement").doesNotExist());

        verify(paiementService).confirmer(41L, 7L);
    }

    @Test
    void unPaiementNonAboutiRepond400() throws Exception {
        when(paiementService.confirmer(anyLong(), anyLong()))
                .thenThrow(new PaiementNonAboutiException());

        confirmer(sessionMembre(7L))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Le paiement n'a pas abouti"));
        verify(paiementService).confirmer(41L, 7L);
    }
}
