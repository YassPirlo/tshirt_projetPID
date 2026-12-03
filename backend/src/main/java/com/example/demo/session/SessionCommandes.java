package com.example.demo.session;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.util.LinkedHashSet;
import java.util.Set;

// Les commandes passées par un VISITEUR (sans compte) dans cette session.
//
// Un visiteur peut acheter sans compte. Pour qu'il puisse ensuite voir son
// récapitulatif, payer et voir la confirmation (GET /api/commandes/{id},
// paiement), on retient ici les numéros de SES commandes. Un autre
// visiteur, qui devinerait un numéro, ne l'a pas dans sa session : 404.
//
// Les commandes d'un MEMBRE n'ont pas besoin de la session : elles portent
// l'id de son compte.
//
// Même principe que SessionPanier : le nom de l'attribut est écrit une
// seule fois, ici. La connexion détruit la session (SessionUtilisateur) :
// un visiteur qui se connecte ensuite ne voit plus ces commandes-là.
public final class SessionCommandes {

    // Le nom de l'attribut. Jamais écrit en dur ailleurs dans le projet.
    private static final String CLE = "idsCommandesVisiteur";

    // Classe utilitaire : pas d'instance possible.
    private SessionCommandes() {
    }

    // Retient une commande que ce visiteur vient de passer.
    public static void ajouter(HttpServletRequest requete, Long idCommande) {
        if (idCommande == null) {
            throw new IllegalArgumentException(
                    "Impossible de retenir une commande qui n'est pas enregistrée");
        }
        HttpSession session = requete.getSession(true);
        // Nouvel ensemble à chaque ajout, puis setAttribute : modifier
        // l'ensemble déjà en session sans le remettre ne serait pas vu par
        // un serveur qui enregistre les sessions (redémarrage, plusieurs
        // serveurs). LinkedHashSet est Serializable, comme il se doit.
        Set<Long> ids = new LinkedHashSet<>(ids(requete));
        ids.add(idCommande);
        session.setAttribute(CLE, ids);
    }

    // Les commandes de ce visiteur, dans l'ordre où il les a passées.
    // Ensemble vide sans session. getSession(false) : lire ne crée rien.
    public static Set<Long> ids(HttpServletRequest requete) {
        HttpSession session = requete.getSession(false);
        if (session == null) {
            return Set.of();
        }
        Object valeur = session.getAttribute(CLE);
        if (!(valeur instanceof Set<?> ensemble)) {
            return Set.of();
        }
        Set<Long> ids = new LinkedHashSet<>();
        for (Object id : ensemble) {
            if (id instanceof Long numero) {
                ids.add(numero);
            }
        }
        return ids;
    }
}
