package com.example.demo.controller;

import com.example.demo.dto.CommandeReponse;
import com.example.demo.dto.CommandeRequete;
import com.example.demo.model.Commande;
import com.example.demo.service.CommandeService;
import com.example.demo.session.SessionCommandes;
import com.example.demo.session.SessionPanier;
import com.example.demo.session.SessionUtilisateur;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

// Création d'une commande (US11), pour les visiteurs comme pour les
// membres : le backlog n'exige pas de compte pour acheter.
//
// Les routes de LECTURE (GET /api/commandes/{id}, GET /api/commandes)
// sont dans CommandeLectureController (Lauryne). Les routes du paiement
// seront dans PaiementController.
@RestController
public class CommandeController {

    private final CommandeService commandeService;

    public CommandeController(CommandeService commandeService) {
        this.commandeService = commandeService;
    }

    // POST /api/commandes
    //  - 201 avec la commande, EN_ATTENTE_PAIEMENT ;
    //  - 400 si le panier est vide, si un champ manque, si le transporteur
    //    est inconnu ou si l'adresse n'existe pas (GestionnaireErreurs).
    @PostMapping("/api/commandes")
    public ResponseEntity<CommandeReponse> creer(HttpServletRequest requete,
                                                 @Valid @RequestBody CommandeRequete commande) {
        Long idUtilisateur = SessionUtilisateur.idConnecte(requete).orElse(null);
        Commande creee = commandeService.creer(
                idUtilisateur, SessionPanier.idPanier(requete).orElse(null), commande);

        // Visiteur : on retient sa commande dans la session, sinon il ne
        // pourrait ni la relire ni la payer (CommandeService.trouverAccessible).
        if (idUtilisateur == null) {
            SessionCommandes.ajouter(requete, creee.getId());
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(CommandeReponse.depuis(creee));
    }
}
