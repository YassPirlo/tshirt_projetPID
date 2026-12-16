package com.example.demo.dto;

import com.example.demo.model.Commande;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Adresse de livraison d'une commande (US11), au format du contrat :
// envoyée par la page Livraison dans POST /api/commandes, et renvoyée dans
// chaque Commande. Mêmes règles qu'à l'inscription ; le pays, le code
// postal et la ville sont en plus vérifiés par AdresseService.
public record AdresseLivraison(
        @NotBlank(message = "Le prénom est obligatoire")
        @Size(max = 100, message = "Le prénom ne peut pas dépasser 100 caractères")
        String prenom,

        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 100, message = "Le nom ne peut pas dépasser 100 caractères")
        String nom,

        // Pré-rempli avec l'email du compte, mais modifiable : c'est à
        // cette adresse que partirait la confirmation de la commande
        @NotBlank(message = "L'email est obligatoire")
        @Email(message = "Format d'email invalide")
        String email,

        @NotBlank(message = "L'adresse est obligatoire")
        @Size(max = 255, message = "L'adresse ne peut pas dépasser 255 caractères")
        String adresse,

        @NotBlank(message = "Le code postal est obligatoire")
        @Size(max = 10, message = "Le code postal ne peut pas dépasser 10 caractères")
        String codePostal,

        @NotBlank(message = "La ville est obligatoire")
        @Size(max = 100, message = "La ville ne peut pas dépasser 100 caractères")
        String ville,

        @NotBlank(message = "Le pays est obligatoire")
        @Size(max = 2, message = "Le pays doit être un code à deux lettres")
        String pays) {

    public static AdresseLivraison depuis(Commande commande) {
        return new AdresseLivraison(commande.getPrenom(), commande.getNom(),
                commande.getEmail(), commande.getAdresse(), commande.getCodePostal(),
                commande.getVille(), commande.getPays());
    }
}
