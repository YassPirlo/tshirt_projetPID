package com.example.demo.controller;

import com.example.demo.dto.InscriptionRequete;
import com.example.demo.model.Utilisateur;
import com.example.demo.service.AdresseInvalideException;
import com.example.demo.service.EmailDejaUtiliseException;
import com.example.demo.service.PanierService;
import com.example.demo.service.UtilisateurService;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Test du controller seul : pas de base de données, le service est simulé.
// Modèle : ProduitControllerTest.
@WebMvcTest(InscriptionController.class)
class InscriptionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UtilisateurService utilisateurService;

    // US8 : le panier du visiteur est rattaché au nouveau compte
    @MockitoBean
    private PanierService panierService;

    private static final String CORPS_VALIDE = """
            {
              "email": "loic@mail.be",
              "motDePasse": "motdepasse123",
              "nom": "Rossel",
              "prenom": "Loïc",
              "adresse": "12 rue des Tests",
              "codePostal": "1000",
              "ville": "Bruxelles",
              "pays": "BE",
              "cgvAcceptees": true
            }
            """;

    // Un compte tel que le service le renverrait après l'avoir enregistré.
    // L'id est normalement donné par la base : on le pose à la main.
    private Utilisateur compteEnregistre() {
        Utilisateur utilisateur = new Utilisateur(
                "loic@mail.be", "$2a$10$hachageBcryptFictif", "Rossel", "Loïc",
                "12 rue des Tests", "1000", "Bruxelles");
        ReflectionTestUtils.setField(utilisateur, "id", 7L);
        return utilisateur;
    }

    @Test
    void creeLeCompteEtRepond201() throws Exception {
        when(utilisateurService.inscrire(any(InscriptionRequete.class)))
                .thenReturn(compteEnregistre());

        mockMvc.perform(post("/api/inscription")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CORPS_VALIDE))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.email").value("loic@mail.be"))
                .andExpect(jsonPath("$.nom").value("Rossel"))
                .andExpect(jsonPath("$.prenom").value("Loïc"));
    }

    // Le hachage du mot de passe ne doit jamais partir dans la réponse.
    @Test
    void neRenvoieJamaisLeMotDePasse() throws Exception {
        when(utilisateurService.inscrire(any(InscriptionRequete.class)))
                .thenReturn(compteEnregistre());

        mockMvc.perform(post("/api/inscription")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CORPS_VALIDE))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.motDePasse").doesNotExist());
    }

    // Après l'inscription, le visiteur est connecté : la session porte
    // l'id du nouveau compte.
    @Test
    void ouvreLaSessionDuNouveauCompte() throws Exception {
        when(utilisateurService.inscrire(any(InscriptionRequete.class)))
                .thenReturn(compteEnregistre());

        MvcResult resultat = mockMvc.perform(post("/api/inscription")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CORPS_VALIDE))
                .andExpect(status().isCreated())
                .andReturn();

        assertThat(SessionUtilisateur.idConnecte(resultat.getRequest()))
                .contains(7L);
    }

    @Test
    void repond409SiLEmailEstDejaPris() throws Exception {
        when(utilisateurService.inscrire(any(InscriptionRequete.class)))
                .thenThrow(new EmailDejaUtiliseException("loic@mail.be"));

        mockMvc.perform(post("/api/inscription")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CORPS_VALIDE))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Un compte existe déjà avec cet email"));
    }

    // Email vide : @Valid refuse la requête avant même d'appeler le service.
    @Test
    void repond400SiLEmailEstVide() throws Exception {
        mockMvc.perform(post("/api/inscription")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "",
                                  "motDePasse": "motdepasse123",
                                  "nom": "Rossel",
                                  "prenom": "Loïc",
                                  "adresse": "12 rue des Tests",
                                  "codePostal": "1000",
                                  "ville": "Bruxelles",
                                  "pays": "BE",
                                  "cgvAcceptees": true
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());

        verify(utilisateurService, never()).inscrire(any());
    }

    // US5 : l'adresse est obligatoire, comme le demande le backlog.
    @Test
    void repond400SiLAdresseManque() throws Exception {
        mockMvc.perform(post("/api/inscription")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CORPS_VALIDE.replace("12 rue des Tests", "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("L'adresse est obligatoire"));

        verify(utilisateurService, never()).inscrire(any());
    }

    // Un mot de passe trop LONG doit dire qu'il est trop long, pas
    // « au moins 8 caractères ».
    @Test
    void repond400AvecLeBonMessageSiLeMotDePasseEstTropLong() throws Exception {
        mockMvc.perform(post("/api/inscription")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CORPS_VALIDE.replace("motdepasse123", "a".repeat(73))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Le mot de passe ne peut pas dépasser 72 caractères"));
    }

    // Email plus long que la colonne (255) : 400 avec un message, pas 500.
    // Le domaine est fait de parties courtes pour rester un email valide.
    @Test
    void repond400SiLEmailDepasse255Caracteres() throws Exception {
        String emailTropLong = "loic@" + "abcdefghi.".repeat(25) + "be";
        mockMvc.perform(post("/api/inscription")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CORPS_VALIDE.replace("loic@mail.be", emailTropLong)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("L'email ne peut pas dépasser 255 caractères"));
    }

    // Mot de passe trop court : preuve que @Valid est bien présent.
    @Test
    void repond400SiLeMotDePasseEstTropCourt() throws Exception {
        mockMvc.perform(post("/api/inscription")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "loic@mail.be",
                                  "motDePasse": "ab",
                                  "nom": "Rossel",
                                  "prenom": "Loïc",
                                  "adresse": "12 rue des Tests",
                                  "codePostal": "1000",
                                  "ville": "Bruxelles",
                                  "pays": "BE",
                                  "cgvAcceptees": true
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Le mot de passe doit faire au moins 8 caractères"));

        verify(utilisateurService, never()).inscrire(any());
    }

    // Case des conditions générales non cochée : refusé avant le service
    @Test
    void repond400SiLesCgvNeSontPasAcceptees() throws Exception {
        mockMvc.perform(post("/api/inscription")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CORPS_VALIDE.replace("\"cgvAcceptees\": true", "\"cgvAcceptees\": false")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Vous devez accepter les conditions générales de vente"));

        verify(utilisateurService, never()).inscrire(any());
    }

    // Champ absent du JSON : il vaut false, donc refusé aussi
    @Test
    void repond400SiLaCaseDesCgvManque() throws Exception {
        mockMvc.perform(post("/api/inscription")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CORPS_VALIDE.replace(",\n  \"cgvAcceptees\": true", "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Vous devez accepter les conditions générales de vente"));

        verify(utilisateurService, never()).inscrire(any());
    }

    // Code postal ou ville inexistants : le service refuse, le message suit
    @Test
    void repond400SiLAdresseNExistePas() throws Exception {
        when(utilisateurService.inscrire(any()))
                .thenThrow(new AdresseInvalideException("Ce code postal n'existe pas en Belgique"));

        mockMvc.perform(post("/api/inscription")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CORPS_VALIDE))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Ce code postal n'existe pas en Belgique"));
    }

    // La session d'un visiteur qui a déjà rempli son panier (12). Le nom de
    // l'attribut n'est pas recopié : on passe par SessionPanier.
    static MockHttpSession sessionVisiteurAvecPanier(Long idPanier) {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        SessionPanier.memoriser(requete, idPanier);
        return (MockHttpSession) requete.getSession(false);
    }

    // US8 : l'id du panier est lu dans la session du VISITEUR, avant que
    // l'inscription ne la remplace par une session neuve.
    @Test
    void rattacheLePanierDuVisiteurAuNouveauCompte() throws Exception {
        when(utilisateurService.inscrire(any(InscriptionRequete.class)))
                .thenReturn(compteEnregistre());

        mockMvc.perform(post("/api/inscription")
                        .session(sessionVisiteurAvecPanier(12L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CORPS_VALIDE))
                .andExpect(status().isCreated());

        verify(panierService).rattacher(12L, 7L);
    }

    @Test
    void sansPanierLeRattachementNeRecoitAucunId() throws Exception {
        when(utilisateurService.inscrire(any(InscriptionRequete.class)))
                .thenReturn(compteEnregistre());

        mockMvc.perform(post("/api/inscription")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CORPS_VALIDE))
                .andExpect(status().isCreated());

        verify(panierService).rattacher(isNull(), eq(7L));
    }
}
