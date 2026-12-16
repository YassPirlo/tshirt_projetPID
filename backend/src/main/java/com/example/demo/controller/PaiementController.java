package com.example.demo.controller;

import com.example.demo.dto.CommandeReponse;
import com.example.demo.dto.PaiementReponse;
import com.example.demo.dto.PaiementRequete;
import com.example.demo.service.NonConnecteException;
import com.example.demo.service.PaiementService;
import com.example.demo.session.SessionUtilisateur;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

// Paiement d'une commande (US10), réservé au membre qui l'a passée.
@RestController
public class PaiementController {

    private final PaiementService paiementService;

    public PaiementController(PaiementService paiementService) {
        this.paiementService = paiementService;
    }

    // POST /api/commandes/{id}/paiement   corps : {"moyen": "BANCONTACT"}
    //  - 200 {"clientSecret": "...", "commande": {...}} pour carte et
    //    Bancontact, {"clientSecret": null, "commande": {... PAYEE}} sinon ;
    //  - 400 moyen absent ou inconnu ; 401 visiteur ; 404 commande
    //    inexistante ou d'un autre ; 409 commande plus en attente de paiement ; 502 Stripe
    //    indisponible (GestionnaireErreurs).
    @PostMapping("/api/commandes/{id}/paiement")
    public PaiementReponse payer(HttpServletRequest requete, @PathVariable Long id,
                                 @Valid @RequestBody PaiementRequete paiement) {
        return PaiementReponse.depuis(paiementService.payer(
                id,
                paiement.moyen(),
                membreConnecte(requete)));
    }

    // POST /api/commandes/{id}/paiement/confirmation   (sans corps)
    // Appelé par la page Paiement quand Stripe y renvoie la personne. Le
    // serveur vérifie le paiement chez Stripe (PaiementService.confirmer).
    //  - 200 avec la commande PAYEE (aussi si elle l'était déjà) ;
    //  - 400 paiement non abouti ; 401 visiteur ;
    //  - 404 commande inexistante ou d'un autre ;
    //  - 409 commande expédiée ou annulée ; 502 Stripe indisponible.
    @PostMapping("/api/commandes/{id}/paiement/confirmation")
    public CommandeReponse confirmer(HttpServletRequest requete, @PathVariable Long id) {
        return CommandeReponse.depuis(paiementService.confirmer(
                id,
                membreConnecte(requete)));
    }

    // L'id du compte connecté, sinon 401 (NonConnecteException).
    private static Long membreConnecte(HttpServletRequest requete) {
        return SessionUtilisateur.idConnecte(requete).orElseThrow(NonConnecteException::new);
    }
}
