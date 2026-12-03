package com.example.demo.session;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Les commandes d'un visiteur sont retenues dans sa session (étape 7).
class SessionCommandesTest {

    @Test
    void retientLesCommandesDansLOrdre() {
        MockHttpServletRequest requete = new MockHttpServletRequest();

        SessionCommandes.ajouter(requete, 41L);
        SessionCommandes.ajouter(requete, 42L);
        SessionCommandes.ajouter(requete, 41L);

        assertThat(SessionCommandes.ids(requete)).containsExactly(41L, 42L);
    }

    @Test
    void aucuneCommandeSansSession() {
        MockHttpServletRequest requete = new MockHttpServletRequest();

        assertThat(SessionCommandes.ids(requete)).isEmpty();
        // Lire ne crée pas de session (ni de cookie)
        assertThat(requete.getSession(false)).isNull();
    }

    // L'ensemble renvoyé est une copie : le modifier ne touche pas la session
    @Test
    void lEnsembleRenvoyeNeModifiePasLaSession() {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        SessionCommandes.ajouter(requete, 41L);

        SessionCommandes.ids(requete).add(99L);

        assertThat(SessionCommandes.ids(requete)).containsExactly(41L);
    }

    // Rappel : la connexion détruit la session, et ces commandes avec
    @Test
    void laConnexionFaitOublierLesCommandesDuVisiteur() {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        SessionCommandes.ajouter(requete, 41L);

        SessionUtilisateur.ouvrir(requete, 7L);

        assertThat(SessionCommandes.ids(requete)).isEmpty();
    }

    @Test
    void refuseUneCommandeSansId() {
        assertThatThrownBy(() -> SessionCommandes.ajouter(new MockHttpServletRequest(), null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
