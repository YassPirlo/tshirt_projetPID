package com.example.demo.session;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.util.Optional;

// Le panier d'un VISITEUR (sans compte) est retrouvé grâce à son id, gardé
// dans la session HTTP. Même principe que SessionUtilisateur : le nom de
// l'attribut est écrit une seule fois, ici, et on garde l'id, pas l'objet.
//
// Le panier d'un MEMBRE n'a pas besoin de la session : il est retrouvé
// par l'id de son compte (PanierRepository.findByUtilisateurId).
//
// ATTENTION À LA CONNEXION (étape 5) : SessionUtilisateur.ouvrir() détruit
// la session pour en créer une neuve (fixation de session). L'id du panier
// du visiteur disparaît avec elle. Il faut donc le lire AVANT d'ouvrir la
// session, puis rattacher ce panier au compte.
public final class SessionPanier {

    // Le nom de l'attribut. Jamais écrit en dur ailleurs dans le projet.
    private static final String CLE = "idPanierVisiteur";

    // Classe utilitaire : pas d'instance possible.
    private SessionPanier() {
    }

    // Retient le panier qu'on vient de créer pour ce visiteur. Crée la
    // session si besoin : c'est le premier ajout au panier.
    public static void memoriser(HttpServletRequest requete, Long idPanier) {
        if (idPanier == null) {
            throw new IllegalArgumentException(
                    "Impossible de mémoriser un panier qui n'est pas enregistré");
        }
        requete.getSession(true).setAttribute(CLE, idPanier);
    }

    // L'id du panier du visiteur, ou Optional.empty() s'il n'en a pas.
    // getSession(false) : lire ne doit pas créer de session (ni de cookie)
    // pour un visiteur qui regarde simplement la boutique.
    public static Optional<Long> idPanier(HttpServletRequest requete) {
        HttpSession session = requete.getSession(false);
        if (session == null) {
            return Optional.empty();
        }
        Object valeur = session.getAttribute(CLE);
        return valeur instanceof Long id ? Optional.of(id) : Optional.empty();
    }

    // Le visiteur n'a plus de panier à lui (rattaché à son compte à la
    // connexion, ou vidé après paiement).
    public static void oublier(HttpServletRequest requete) {
        HttpSession session = requete.getSession(false);
        if (session != null) {
            session.removeAttribute(CLE);
        }
    }
}
