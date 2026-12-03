package com.example.demo.dto;

import jakarta.validation.constraints.NotNull;

// Corps de PATCH /api/panier/lignes/{id} : {"quantite": 2}
//
// Les bornes 1 à 99 sont vérifiées par PanierService (même message que
// pour l'ajout au-delà de 99), pas ici : une seule règle, à un seul endroit.
public record ModificationQuantiteRequete(
        @NotNull(message = "La quantité est obligatoire")
        Integer quantite) {
}
