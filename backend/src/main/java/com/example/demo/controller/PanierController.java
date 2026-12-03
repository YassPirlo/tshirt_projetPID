package com.example.demo.controller;

import com.example.demo.dto.AjoutPanierRequete;
import com.example.demo.dto.PanierReponse;
import com.example.demo.model.Panier;
import com.example.demo.service.PanierService;
import com.example.demo.session.SessionPanier;
import com.example.demo.session.SessionUtilisateur;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

// Panier (US8, US9), pour les visiteurs comme pour les membres.
//
// Le panier n'est JAMAIS désigné par un id venu du client : il est déduit
// de la session (compte connecté, ou panier du visiteur). Personne ne peut
// donc lire ou remplir le panier d'un autre.
//
// Toutes les routes renvoient le panier complet au format PanierReponse :
// le front le remplace tel quel, sans recalculer de total.
@RestController
public class PanierController {

    private final PanierService panierService;

    public PanierController(PanierService panierService) {
        this.panierService = panierService;
    }

    // GET /api/panier : 200 avec le panier, vide s'il n'y en a pas encore.
    // Ne crée ni panier ni session : appelé à chaque chargement du site.
    @GetMapping("/api/panier")
    public PanierReponse panier(HttpServletRequest requete) {
        return panierService.trouver(idUtilisateur(requete), idPanierVisiteur(requete))
                .map(PanierReponse::depuis)
                .orElseGet(PanierReponse::vide);
    }

    // POST /api/panier/lignes {"produitId": 3} : ajoute 1 exemplaire.
    //  - 201 avec le panier à jour ;
    //  - 404 si le produit n'existe pas, 400 si produitId manque ou si la
    //    ligne est déjà à 99 (GestionnaireErreurs).
    @PostMapping("/api/panier/lignes")
    public ResponseEntity<PanierReponse> ajouter(HttpServletRequest requete,
                                                 @Valid @RequestBody AjoutPanierRequete ajout) {
        Long idUtilisateur = idUtilisateur(requete);
        Panier panier = panierService.ajouter(
                idUtilisateur, idPanierVisiteur(requete), ajout.produitId());

        // Visiteur : on retient son panier dans la session, sinon il le
        // perdrait dès l'appel suivant. Un membre le retrouve par son compte.
        if (idUtilisateur == null) {
            SessionPanier.memoriser(requete, panier.getId());
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(PanierReponse.depuis(panier));
    }

    private static Long idUtilisateur(HttpServletRequest requete) {
        return SessionUtilisateur.idConnecte(requete).orElse(null);
    }

    private static Long idPanierVisiteur(HttpServletRequest requete) {
        return SessionPanier.idPanier(requete).orElse(null);
    }
}
