package com.example.demo.controller;

import com.example.demo.dto.PaiementReponse;
import com.example.demo.dto.PaiementRequete;
import com.example.demo.service.PaiementService;
import com.example.demo.session.SessionCommandes;
import com.example.demo.session.SessionPanier;
import com.example.demo.session.SessionUtilisateur;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

// Paiement d'une commande (US10), pour les visiteurs comme pour les membres.
// La confirmation (POST .../paiement/confirmation) viendra à l'étape 11.
@RestController
public class PaiementController {

    private final PaiementService paiementService;

    public PaiementController(PaiementService paiementService) {
        this.paiementService = paiementService;
    }

    // POST /api/commandes/{id}/paiement   corps : {"moyen": "BANCONTACT"}
    //  - 200 {"clientSecret": "...", "commande": {...}} pour carte et
    //    Bancontact, {"clientSecret": null, "commande": {... PAYEE}} sinon ;
    //  - 400 moyen absent ou inconnu ; 404 commande inexistante ou d'un
    //    autre ; 409 commande plus en attente de paiement ; 502 Stripe
    //    indisponible (GestionnaireErreurs).
    @PostMapping("/api/commandes/{id}/paiement")
    public PaiementReponse payer(HttpServletRequest requete, @PathVariable Long id,
                                 @Valid @RequestBody PaiementRequete paiement) {
        return PaiementReponse.depuis(paiementService.payer(
                id,
                paiement.moyen(),
                SessionUtilisateur.idConnecte(requete).orElse(null),
                SessionCommandes.ids(requete),
                SessionPanier.idPanier(requete).orElse(null)));
    }
}
