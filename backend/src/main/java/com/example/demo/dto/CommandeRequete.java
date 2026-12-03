package com.example.demo.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

// Corps de POST /api/commandes (US11) :
//   {"adresseLivraison": {...}, "transporteur": "BPOST_DOMICILE"}
//
// Ni articles ni prix : la commande est faite à partir du panier de la
// session, avec les prix de la base et les frais du transporteur choisi.
//
// transporteur est un String et non un Transporteur : un code inconnu
// ferait échouer Jackson AVANT la validation, avec une erreur illisible
// pour le front. CommandeService le convertit et répond 400 « Mode de
// livraison inconnu ».
public record CommandeRequete(
        // @Valid : valide aussi les champs de l'adresse
        @NotNull(message = "L'adresse de livraison est obligatoire")
        @Valid
        AdresseLivraison adresseLivraison,

        @NotBlank(message = "Le mode de livraison est obligatoire")
        String transporteur) {
}
