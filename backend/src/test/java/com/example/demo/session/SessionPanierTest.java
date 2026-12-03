package com.example.demo.session;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Le panier d'un visiteur est retrouvé grâce à son id gardé en session.
class SessionPanierTest {

    @Test
    void memoriseLePanierPuisRelitSonId() {
        MockHttpServletRequest requete = new MockHttpServletRequest();

        SessionPanier.memoriser(requete, 12L);

        assertThat(SessionPanier.idPanier(requete)).contains(12L);
    }

    @Test
    void aucunPanierSansSession() {
        MockHttpServletRequest requete = new MockHttpServletRequest();

        assertThat(SessionPanier.idPanier(requete)).isEmpty();
    }

    // Un visiteur qui regarde la boutique sans rien ajouter ne doit pas
    // recevoir de cookie de session.
    @Test
    void lireNeCreePasDeSession() {
        MockHttpServletRequest requete = new MockHttpServletRequest();

        SessionPanier.idPanier(requete);

        assertThat(requete.getSession(false)).isNull();
    }

    @Test
    void oublierRetireLePanierSansFermerLaSession() {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        SessionPanier.memoriser(requete, 12L);
        SessionUtilisateur.ouvrir(requete, 7L);
        SessionPanier.memoriser(requete, 12L);

        SessionPanier.oublier(requete);

        assertThat(SessionPanier.idPanier(requete)).isEmpty();
        // La connexion, elle, est toujours là
        assertThat(SessionUtilisateur.idConnecte(requete)).contains(7L);
    }

    // Rappel pour l'étape 5 : la connexion détruit la session, et l'id du
    // panier du visiteur avec. Il faut le lire AVANT SessionUtilisateur.ouvrir().
    @Test
    void laConnexionFaitPerdreLIdDuPanierVisiteur() {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        SessionPanier.memoriser(requete, 12L);

        SessionUtilisateur.ouvrir(requete, 7L);

        assertThat(SessionPanier.idPanier(requete)).isEmpty();
    }

    @Test
    void refuseUnPanierSansId() {
        MockHttpServletRequest requete = new MockHttpServletRequest();

        assertThatThrownBy(() -> SessionPanier.memoriser(requete, null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
