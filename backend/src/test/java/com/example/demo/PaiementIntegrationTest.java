package com.example.demo;

import com.example.demo.model.Commande;
import com.example.demo.model.MoyenPaiement;
import com.example.demo.model.StatutCommande;
import com.example.demo.repository.CommandeRepository;
import com.example.demo.service.EtatPaiement;
import com.example.demo.service.IntentionPaiement;
import com.example.demo.service.PaiementIndisponibleException;
import com.example.demo.service.PasserelleStripe;
import com.example.demo.session.SessionUtilisateur;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Étape 9 (US10) de bout en bout sur H2 : panier -> commande -> paiement.
// PasserelleStripe est remplacée par un faux : aucun appel à Stripe.
// Panier du membre 5 : 2 t-shirts bleus (21,99) + 1 blanc (19,99) + bpost
// 4,95 = 68,92 €. Seuls les membres connectés commandent et paient.
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Sql({"/donnees-test.sql", "/localites-test.sql"})
class PaiementIntegrationTest {

    private static final String COMMANDE = """
            {"adresseLivraison": {"prenom": "Léa", "nom": "Martin", "email": "lea@face.be",
              "adresse": "Rue Haute 12", "codePostal": "4000", "ville": "Liège", "pays": "BE"},
             "transporteur": "BPOST_DOMICILE"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CommandeRepository commandeRepository;

    @MockitoBean
    private PasserelleStripe passerelleStripe;

    private MockHttpSession session;
    private long idCommande;

    @BeforeEach
    void membreAvecUneCommande() throws Exception {
        when(passerelleStripe.creerPaiement(anyLong(), any(), any()))
                .thenReturn(new IntentionPaiement("pi_test_123", "pi_test_123_secret_xyz"));

        session = sessionMembre(5L);
        for (int produitId : new int[] {3, 3, 1}) {
            mockMvc.perform(post("/api/panier/lignes").session(session)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"produitId\": " + produitId + "}"))
                    .andExpect(status().isCreated());
        }
        String reponse = mockMvc.perform(post("/api/commandes").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(COMMANDE))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        idCommande = ((Integer) JsonPath.read(reponse, "$.id")).longValue();
    }

    private ResultActions payer(MockHttpSession avec, long id, String corps) throws Exception {
        return mockMvc.perform(post("/api/commandes/" + id + "/paiement")
                .session(avec)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corps));
    }

    private ResultActions payer(String moyen) throws Exception {
        return payer(session, idCommande, "{\"moyen\": \"" + moyen + "\"}");
    }

    private Commande enBase() {
        return commandeRepository.findById(idCommande).orElseThrow();
    }

    @Test
    void parCarteRenvoieLeClientSecretEtLaCommande() throws Exception {
        payer("CARTE_CREDIT")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clientSecret").value("pi_test_123_secret_xyz"))
                .andExpect(jsonPath("$.commande.id").value(idCommande))
                .andExpect(jsonPath("$.commande.statut").value("EN_ATTENTE_PAIEMENT"))
                .andExpect(jsonPath("$.commande.moyenPaiement").value("CARTE_CREDIT"))
                // La référence Stripe reste côté serveur
                .andExpect(jsonPath("$.commande.referencePaiement").doesNotExist());

        // Montant calculé par le serveur, en centimes
        verify(passerelleStripe).creerPaiement(6892L, MoyenPaiement.CARTE_CREDIT, idCommande);
        assertThat(enBase().getReferencePaiement()).isEqualTo("pi_test_123");
    }

    // Un montant glissé dans la requête est ignoré : seul le total en base compte
    @Test
    void unMontantEnvoyeParLeNavigateurEstIgnore() throws Exception {
        payer(session, idCommande, "{\"moyen\": \"BANCONTACT\", \"montant\": 1, \"total\": 0.01}")
                .andExpect(status().isOk());

        verify(passerelleStripe).creerPaiement(eq(6892L), eq(MoyenPaiement.BANCONTACT), any());
    }

    @Test
    void unMoyenSimulePayeLaCommandeEtVideLePanier() throws Exception {
        payer("PAYSAFECARD")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clientSecret").isEmpty())
                .andExpect(jsonPath("$.commande.statut").value("PAYEE"))
                .andExpect(jsonPath("$.commande.moyenPaiement").value("PAYSAFECARD"));

        assertThat(enBase().getStatut()).isEqualTo(StatutCommande.PAYEE);
        mockMvc.perform(get("/api/panier").session(session))
                .andExpect(jsonPath("$.nombreArticles").value(0));
        verifyNoInteractions(passerelleStripe);
    }

    // Par carte, rien n'est encore payé : le panier reste plein
    @Test
    void parCarteLePanierResteRempli() throws Exception {
        payer("CARTE_DEBIT").andExpect(status().isOk());

        mockMvc.perform(get("/api/panier").session(session))
                .andExpect(jsonPath("$.nombreArticles").value(3));
    }

    @Test
    void uneCommandeDejaPayeeRepond409() throws Exception {
        payer("VIREMENT").andExpect(status().isOk());

        payer("CARTE_CREDIT")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Cette commande n'est plus en attente de paiement"));
        verifyNoInteractions(passerelleStripe);
    }

    // Un autre membre ne peut pas payer (ni voir) la commande
    @Test
    void laCommandeDUnAutreRepond404() throws Exception {
        payer(sessionMembre(8L), idCommande, "{\"moyen\": \"PAYPAL\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Cette commande n'existe pas"));
        assertThat(enBase().getStatut()).isEqualTo(StatutCommande.EN_ATTENTE_PAIEMENT);
    }

    // Un visiteur doit se connecter : 401, et rien ne change
    @Test
    void unVisiteurRecoit401() throws Exception {
        payer(new MockHttpSession(), idCommande, "{\"moyen\": \"PAYPAL\"}")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Vous n'êtes pas connecté"));
        confirmer(new MockHttpSession(), idCommande)
                .andExpect(status().isUnauthorized());
        assertThat(enBase().getStatut()).isEqualTo(StatutCommande.EN_ATTENTE_PAIEMENT);
    }

    @Test
    void uneCommandeInexistanteRepond404() throws Exception {
        payer(session, 999_999L, "{\"moyen\": \"PAYPAL\"}")
                .andExpect(status().isNotFound());
    }

    @Test
    void unMoyenInconnuOuAbsentRepond400() throws Exception {
        payer("BITCOIN")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Moyen de paiement inconnu"));
        payer(session, idCommande, "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Choisissez un moyen de paiement"));
    }

    @Test
    void stripeIndisponibleRepond502() throws Exception {
        when(passerelleStripe.creerPaiement(anyLong(), any(), any()))
                .thenThrow(new PaiementIndisponibleException());

        payer("BANCONTACT")
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message")
                        .value("Le paiement est momentanément indisponible, réessayez plus tard"));
        assertThat(enBase().getStatut()).isEqualTo(StatutCommande.EN_ATTENTE_PAIEMENT);
    }

    // ---- Étape 11 : POST /api/commandes/{id}/paiement/confirmation ----

    private ResultActions confirmer(MockHttpSession avec, long id) throws Exception {
        return mockMvc.perform(post("/api/commandes/" + id + "/paiement/confirmation").session(avec));
    }

    // Stripe dira que le paiement pi_test_123 a ce statut et ce montant
    private void stripeDit(String statut, long centimes) {
        when(passerelleStripe.lirePaiement("pi_test_123"))
                .thenReturn(new EtatPaiement(statut, centimes, "eur", String.valueOf(idCommande)));
    }

    @Test
    void confirmeUnPaiementParCarteReussi() throws Exception {
        payer("CARTE_CREDIT").andExpect(status().isOk());
        stripeDit("succeeded", 6892);

        confirmer(session, idCommande)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(idCommande))
                .andExpect(jsonPath("$.statut").value("PAYEE"))
                .andExpect(jsonPath("$.moyenPaiement").value("CARTE_CREDIT"));

        assertThat(enBase().getStatut()).isEqualTo(StatutCommande.PAYEE);
        mockMvc.perform(get("/api/panier").session(session))
                .andExpect(jsonPath("$.nombreArticles").value(0));
    }

    // Page de retour rechargée : toujours 200, Stripe n'est relu qu'une fois
    @Test
    void confirmerDeuxFoisNeFaitPasDErreur() throws Exception {
        payer("BANCONTACT").andExpect(status().isOk());
        stripeDit("succeeded", 6892);

        confirmer(session, idCommande).andExpect(status().isOk());
        confirmer(session, idCommande)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("PAYEE"));
        verify(passerelleStripe, times(1)).lirePaiement("pi_test_123");
    }

    @Test
    void unPaiementRefuseRepond400EtGardeLePanier() throws Exception {
        payer("CARTE_DEBIT").andExpect(status().isOk());
        stripeDit("requires_payment_method", 0);

        confirmer(session, idCommande)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Le paiement n'a pas abouti"));

        assertThat(enBase().getStatut()).isEqualTo(StatutCommande.EN_ATTENTE_PAIEMENT);
        mockMvc.perform(get("/api/panier").session(session))
                .andExpect(jsonPath("$.nombreArticles").value(3));
    }

    @Test
    void unMontantDifferentDuTotalRepond400() throws Exception {
        payer("CARTE_CREDIT").andExpect(status().isOk());
        stripeDit("succeeded", 100);

        confirmer(session, idCommande).andExpect(status().isBadRequest());
        assertThat(enBase().getStatut()).isEqualTo(StatutCommande.EN_ATTENTE_PAIEMENT);
    }

    @Test
    void sansPaiementDemarreRepond400() throws Exception {
        confirmer(session, idCommande)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Le paiement n'a pas abouti"));
    }

    @Test
    void unAutreMembreNePeutPasConfirmer() throws Exception {
        payer("CARTE_CREDIT").andExpect(status().isOk());
        stripeDit("succeeded", 6892);

        confirmer(sessionMembre(8L), idCommande).andExpect(status().isNotFound());
        assertThat(enBase().getStatut()).isEqualTo(StatutCommande.EN_ATTENTE_PAIEMENT);
    }

    // ---- Étape 12 : paiement par un membre connecté ----

    private static MockHttpSession sessionMembre(Long id) {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        SessionUtilisateur.ouvrir(requete, id);
        return (MockHttpSession) requete.getSession(false);
    }

    // Membre 7 : un t-shirt bleu (21,99) + retrait en magasin (0) = 21,99 €
    private long commandeDuMembre(MockHttpSession membre) throws Exception {
        mockMvc.perform(post("/api/panier/lignes").session(membre)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"produitId\": 3}"))
                .andExpect(status().isCreated());
        String reponse = mockMvc.perform(post("/api/commandes").session(membre)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(COMMANDE.replace("BPOST_DOMICILE", "RETRAIT")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Integer) JsonPath.read(reponse, "$.id")).longValue();
    }

    @Test
    void unMembrePaieParCarteEtSonPanierEstVideALaConfirmation() throws Exception {
        MockHttpSession membre = sessionMembre(7L);
        long id = commandeDuMembre(membre);
        when(passerelleStripe.lirePaiement("pi_test_123"))
                .thenReturn(new EtatPaiement("succeeded", 2199, "eur", String.valueOf(id)));

        payer(membre, id, "{\"moyen\": \"CARTE_CREDIT\"}").andExpect(status().isOk());
        verify(passerelleStripe).creerPaiement(2199L, MoyenPaiement.CARTE_CREDIT, id);
        mockMvc.perform(post("/api/commandes/" + id + "/paiement/confirmation").session(membre))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("PAYEE"));

        mockMvc.perform(get("/api/panier").session(membre))
                .andExpect(jsonPath("$.nombreArticles").value(0));
        // Le panier d'un autre membre (le 5) n'est pas touché
        mockMvc.perform(get("/api/panier").session(session))
                .andExpect(jsonPath("$.nombreArticles").value(3));
    }

    // La commande d'un membre : ni un autre membre, ni un visiteur
    @Test
    void laCommandeDUnMembreNePeutEtrePayeeQueParLui() throws Exception {
        long id = commandeDuMembre(sessionMembre(7L));

        payer(sessionMembre(8L), id, "{\"moyen\": \"PAYPAL\"}").andExpect(status().isNotFound());
        payer(session, id, "{\"moyen\": \"PAYPAL\"}").andExpect(status().isNotFound());
        payer(new MockHttpSession(), id, "{\"moyen\": \"PAYPAL\"}")
                .andExpect(status().isUnauthorized());
        payer(sessionMembre(7L), id, "{\"moyen\": \"PAYPAL\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.commande.statut").value("PAYEE"));
    }
}
