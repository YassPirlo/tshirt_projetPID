package com.example.demo;

import com.example.demo.dto.InscriptionRequete;
import com.example.demo.service.UtilisateurService;

import org.junit.jupiter.api.BeforeEach;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// US4 de bout en bout : vrai service, vrai BCrypt, vraie base H2.
//
// Fichier séparé d'ApiIntegrationTest pour que l'US4 ne touche à aucun
// fichier partagé avec les autres US.
//
// @Transactional : le compte créé avant chaque test est annulé à la fin du
// test, donc chaque test repart d'une table utilisateur vide.
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
// L'inscription vérifie le code postal et la ville : il faut les localités
@Sql("/localites-test.sql")
class ConnexionIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UtilisateurService utilisateurService;

    @BeforeEach
    void creerUnCompte() {
        utilisateurService.inscrire(new InscriptionRequete(
                "yassine@mail.be", "motdepasse123", "Vitullo", "Yassine",
                "12 rue des Tests", "1000", "Bruxelles", "BE", true));
    }

    private MvcResult seConnecter(String email, String motDePasse, int statutAttendu)
            throws Exception {
        String corps = "{\"email\":\"" + email + "\",\"motDePasse\":\"" + motDePasse + "\"}";
        return mockMvc.perform(post("/api/connexion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corps))
                .andExpect(status().is(statutAttendu))
                .andReturn();
    }

    @Test
    void connexionAvecLeMotDePasseChoisiALInscription() throws Exception {
        mockMvc.perform(post("/api/connexion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"Yassine@Mail.be\",\"motDePasse\":\"motdepasse123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("yassine@mail.be"))
                .andExpect(jsonPath("$.motDePasse").doesNotExist());
    }

    // Force brute : après 5 échecs, même le bon mot de passe est refusé
    // (sinon l'attaquant saurait quand il l'a trouvé). Compte et adresse IP
    // propres à ce test : le compteur dure le temps du contexte Spring.
    @Test
    void bloqueApres5EchecsMemeAvecLeBonMotDePasse() throws Exception {
        utilisateurService.inscrire(new InscriptionRequete(
                "force.brute@mail.be", "motdepasse123", "Test", "Brute",
                "12 rue des Tests", "1000", "Bruxelles", "BE", true));
        String ip = "203.0.113.9";

        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/connexion")
                            .with(requete -> { requete.setRemoteAddr(ip); return requete; })
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"force.brute@mail.be\",\"motDePasse\":\"faux" + i + "xxxxx\"}"))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post("/api/connexion")
                        .with(requete -> { requete.setRemoteAddr(ip); return requete; })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"Force.Brute@mail.be\",\"motDePasse\":\"motdepasse123\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "900"))
                .andExpect(jsonPath("$.message").value("Trop d'essais de connexion. Réessayez dans 15 minutes."));
    }

    // POINT NOTÉ — énumération de comptes : email inconnu et mot de passe
    // faux doivent être indiscernables, statut ET corps.
    @Test
    void emailInconnuEtMauvaisMotDePasseDonnentLaMemeReponse() throws Exception {
        MvcResult emailInconnu = seConnecter("inconnu@mail.be", "motdepasse123", 401);
        MvcResult mauvaisMotDePasse = seConnecter("yassine@mail.be", "mauvais12345", 401);

        assertThat(emailInconnu.getResponse().getContentAsString())
                .isEqualTo(mauvaisMotDePasse.getResponse().getContentAsString());
    }

    // Connexion (US4) puis profil : le profil doit relire la session que la
    // connexion a ouverte. C'est ce qui garde « Bienvenue, <prénom> » après
    // un F5. Si les deux n'utilisaient pas le même nom d'attribut de session,
    // chacun passerait ses propres tests et seul ce test échouerait.
    @Test
    void apresLaConnexionLeProfilRetrouveLeCompte() throws Exception {
        MvcResult connexion = seConnecter("yassine@mail.be", "motdepasse123", 200);
        MockHttpSession session = (MockHttpSession) connexion.getRequest().getSession(false);

        mockMvc.perform(get("/api/profil").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.prenom").value("Yassine"))
                .andExpect(jsonPath("$.ville").value("Bruxelles"));
    }
}
