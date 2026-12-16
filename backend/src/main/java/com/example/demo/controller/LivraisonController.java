package com.example.demo.controller;

import com.example.demo.model.Transporteur;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

// GET /api/livraison/transporteurs : les modes de livraison proposés (US11).
//
// Le front l'appelle pour afficher le nom, le délai et les frais de chaque
// transporteur. Public : la liste n'a rien de personnel (commander, en
// revanche, demande d'être connecté).
//
// Les valeurs viennent de l'enum Transporteur, la SEULE source des frais de
// port. Ce que le front affiche ici n'est qu'indicatif : à la création de la
// commande, le serveur relit les frais dans l'enum (CommandeService).
@RestController
public class LivraisonController {

    // Format « Transporteurs » du contrat (onglet « Règles communes »).
    // Défini ici plutôt que dans le dossier dto, qui est celui de Yassine.
    public record TransporteurReponse(String code, String nom, BigDecimal frais, String delai) {

        static TransporteurReponse depuis(Transporteur transporteur) {
            return new TransporteurReponse(transporteur.getCode(), transporteur.getNom(),
                    transporteur.getFrais(), transporteur.getDelai());
        }
    }

    @GetMapping("/api/livraison/transporteurs")
    public List<TransporteurReponse> transporteurs() {
        return Arrays.stream(Transporteur.values())
                .map(TransporteurReponse::depuis)
                .toList();
    }
}