package com.example.demo.controller;

import com.example.demo.model.Commande;
import com.example.demo.model.Transporteur;
import com.example.demo.repository.CommandeRepository;
import com.example.demo.service.CommandeService;
import com.example.demo.session.SessionUtilisateur;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Test du controller seul : pas de base de données, le service et le
// repository sont simulés.
@WebMvcTest(CommandeLectureController.class)
class CommandeLectureControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CommandeService commandeService;

    @MockitoBean
    private CommandeRepository commandeRepository;

    // Une session de membre, telle que la connexion (US4) la laisse
    private MockHttpSession sessionMembre(Long id) {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        SessionUtilisateur.ouvrir(requete, id);
        return (MockHttpSession) requete.getSession(false);
    }

    private Commande commande(Long id, Long idUtilisateur) {
        Commande commande = new Commande(idUtilisateur, "Léa", "Martin", "lea@face.be",
                "Rue Haute 12", "4000", "Liège", "BE", Transporteur.BPOST_DOMICILE);
        ReflectionTestUtils.setField(commande, "id", id);
        return commande;
    }

    // --- GET /api/commandes/{id} ---

    @Test
    void renvoieLaCommandeDUnMembre() throws Exception {
        when(commandeService.trouverAccessible(41L, 7L))
                .thenReturn(Optional.of(commande(41L, 7L)));

        mockMvc.perform(get("/api/commandes/41").session(sessionMembre(7L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(41))
                .andExpect(jsonPath("$.statut").value("EN_ATTENTE_PAIEMENT"))
                .andExpect(jsonPath("$.transporteur.code").value("BPOST_DOMICILE"))
                .andExpect(jsonPath("$.adresseLivraison.ville").value("Liège"));
    }

    // La commande d'un autre, ou qui n'existe pas : même réponse, 404
    @Test
    void repond404SiLaCommandeNEstPasAccessible() throws Exception {
        when(commandeService.trouverAccessible(99L, 7L))
                .thenReturn(Optional.empty());

        mockMvc.perform(get("/api/commandes/99").session(sessionMembre(7L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Cette commande n'existe pas"));
    }

    // Seuls les membres ont des commandes : un visiteur reçoit 401, sans
    // que le service soit consulté ni qu'une session soit créée
    @Test
    void repond401PourUnVisiteur() throws Exception {
        MvcResult resultat = mockMvc.perform(get("/api/commandes/41"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Vous n'êtes pas connecté"))
                .andReturn();

        assertThat(resultat.getRequest().getSession(false)).isNull();
        verifyNoInteractions(commandeService);
    }

    @Test
    void repond400SiLeNumeroNEstPasUnNombre() throws Exception {
        mockMvc.perform(get("/api/commandes/abc"))
                .andExpect(status().isBadRequest());
    }

    // --- GET /api/commandes ---

    @Test
    void renvoieLesCommandesDuMembreDansLOrdreDuRepository() throws Exception {
        when(commandeRepository.findByUtilisateurIdOrderByDateDesc(7L))
                .thenReturn(List.of(commande(42L, 7L), commande(41L, 7L)));

        mockMvc.perform(get("/api/commandes").session(sessionMembre(7L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(42))
                .andExpect(jsonPath("$[1].id").value(41));
    }

    @Test
    void renvoieUneListeVideSiLeMembreNAPasCommande() throws Exception {
        when(commandeRepository.findByUtilisateurIdOrderByDateDesc(7L))
                .thenReturn(List.of());

        mockMvc.perform(get("/api/commandes").session(sessionMembre(7L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // Un visiteur n'a pas d'historique : 401, et aucune session créée
    @Test
    void repond401ALUnVisiteurEtNEnCreePas() throws Exception {
        MvcResult resultat = mockMvc.perform(get("/api/commandes"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").exists())
                .andReturn();

        assertThat(resultat.getRequest().getSession(false)).isNull();
    }
}