package com.example.demo.controller;

import com.example.demo.dto.CommandeReponse;
import com.example.demo.dto.ErreurReponse;
import com.example.demo.model.Commande;
import com.example.demo.repository.CommandeRepository;
import com.example.demo.service.CommandeIntrouvableException;
import com.example.demo.service.CommandeService;
import com.example.demo.session.SessionCommandes;
import com.example.demo.session.SessionUtilisateur;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// Lecture des commandes (US11) : le récapitulatif d'une commande et la page
// « Mes commandes ». La création est dans CommandeController, le paiement
// dans PaiementController.
@RestController
public class CommandeLectureController {

    private final CommandeService commandeService;
    private final CommandeRepository commandeRepository;

    // Le repository est utilisé directement pour la liste : CommandeService
    // appartient à Yassine, et lister les commandes d'un compte n'ajoute
    // aucune règle métier à écrire.
    public CommandeLectureController(CommandeService commandeService,
                                     CommandeRepository commandeRepository) {
        this.commandeService = commandeService;
        this.commandeRepository = commandeRepository;
    }

    // GET /api/commandes/{id} : le récapitulatif d'une commande.
    //
    //  - 200 si la commande est celle du membre connecté, ou celle passée
    //    par cette session de visiteur ;
    //  - 404 sinon, que la commande n'existe pas ou soit celle de quelqu'un
    //    d'autre : on ne révèle pas qu'un numéro existe
    //    (GestionnaireErreurs).
    //
    // La règle d'accès est écrite UNE fois, dans trouverAccessible : on ne
    // la recopie pas ici.
    @GetMapping("/api/commandes/{id}")
    public CommandeReponse commande(HttpServletRequest requete, @PathVariable Long id) {
        Long idUtilisateur = SessionUtilisateur.idConnecte(requete).orElse(null);
        Commande commande = commandeService
                .trouverAccessible(id, idUtilisateur, SessionCommandes.ids(requete))
                .orElseThrow(CommandeIntrouvableException::new);
        return CommandeReponse.depuis(commande);
    }

    // GET /api/commandes : les commandes du membre connecté, les plus
    // récentes d'abord.
    //
    //  - 200 avec la liste (vide si le membre n'a rien commandé) ;
    //  - 401 pour un visiteur : il n'a pas de compte, donc pas d'historique.
    //    Ses commandes de la session se lisent une par une, avec leur numéro.
    @GetMapping("/api/commandes")
    public ResponseEntity<?> mesCommandes(HttpServletRequest requete) {
        return SessionUtilisateur.idConnecte(requete)
                .<ResponseEntity<?>>map(id -> {
                    List<CommandeReponse> commandes = commandeRepository
                            .findByUtilisateurIdOrderByDateDesc(id).stream()
                            .map(CommandeReponse::depuis)
                            .toList();
                    return ResponseEntity.ok(commandes);
                })
                .orElseGet(() -> ResponseEntity
                        .status(HttpStatus.UNAUTHORIZED)
                        .body(new ErreurReponse("Vous n'êtes pas connecté")));
    }
}