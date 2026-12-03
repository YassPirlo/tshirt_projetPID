package com.example.demo.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// Correspond à la table "panier" de database/schema.sql (US8, US9).
//
// Deux sortes de paniers :
//  - celui d'un VISITEUR : utilisateurId est null, et son id est gardé dans
//    la session HTTP (voir SessionPanier) ;
//  - celui d'un MEMBRE : utilisateurId est l'id de son compte. Il n'en a
//    qu'un (colonne UNIQUE), qu'il retrouve à chaque connexion.
@Entity
public class Panier {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // L'id du compte, pas l'objet Utilisateur : lire un panier n'a pas
    // besoin de charger le compte (ni son mot de passe haché).
    @Column(unique = true)
    private Long utilisateurId;

    @Column(nullable = false)
    private LocalDateTime dateCreation;

    // Les lignes appartiennent au panier :
    //  - cascade : enregistrer le panier enregistre ses lignes ;
    //  - orphanRemoval : retirer une ligne de la liste la supprime en base.
    // OrderBy : les lignes reviennent dans l'ordre où elles ont été ajoutées.
    @OneToMany(mappedBy = "panier", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<LignePanier> lignes = new ArrayList<>();

    // Constructeur vide obligatoire pour Hibernate
    public Panier() {
    }

    // utilisateurId null : panier d'un visiteur
    public Panier(Long utilisateurId) {
        this.utilisateurId = utilisateurId;
        this.dateCreation = LocalDateTime.now();
    }

    // La ligne de ce produit, s'il est déjà dans le panier
    public Optional<LignePanier> ligneDuProduit(Long produitId) {
        return lignes.stream()
                .filter(ligne -> ligne.getProduit().getId().equals(produitId))
                .findFirst();
    }

    public Long getId() {
        return id;
    }

    public Long getUtilisateurId() {
        return utilisateurId;
    }

    // Étape 5 (US8) : le panier d'un visiteur est rattaché au compte qui
    // se connecte ou s'inscrit.
    public void setUtilisateurId(Long utilisateurId) {
        this.utilisateurId = utilisateurId;
    }

    public LocalDateTime getDateCreation() {
        return dateCreation;
    }

    public List<LignePanier> getLignes() {
        return lignes;
    }
}
