package com.example.demo.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;

// Correspond à la table "ligne_panier" de database/schema.sql (US8, US9).
//
// Un produit n'apparaît qu'une fois par panier (contrainte UNIQUE, aussi
// déclarée ici pour la base H2 des tests) : l'ajouter une deuxième fois
// augmente la quantité au lieu de créer une deuxième ligne.
//
// Il n'y a PAS de prix ici : il est toujours relu dans la table produit.
// Un prix envoyé par le navigateur n'est jamais cru.
@Entity
@Table(uniqueConstraints = @UniqueConstraint(
        name = "uk_ligne_panier_produit", columnNames = {"panier_id", "produit_id"}))
public class LignePanier {

    // Bornes de la quantité d'une ligne (400 en dehors, étape 4)
    public static final int QUANTITE_MIN = 1;
    public static final int QUANTITE_MAX = 99;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "panier_id")
    private Panier panier;

    @ManyToOne(optional = false)
    @JoinColumn(name = "produit_id")
    private Produit produit;

    @Column(nullable = false)
    private int quantite;

    // Constructeur vide obligatoire pour Hibernate
    public LignePanier() {
    }

    public LignePanier(Panier panier, Produit produit, int quantite) {
        this.panier = panier;
        this.produit = produit;
        this.quantite = quantite;
    }

    // Prix du produit × quantité, calculé en BigDecimal : avec des double,
    // 3 × 19,99 ne donnerait pas exactement 59,97.
    public BigDecimal getTotal() {
        return produit.getPrix().multiply(BigDecimal.valueOf(quantite));
    }

    public Long getId() {
        return id;
    }

    public Panier getPanier() {
        return panier;
    }

    public Produit getProduit() {
        return produit;
    }

    public int getQuantite() {
        return quantite;
    }

    public void setQuantite(int quantite) {
        this.quantite = quantite;
    }
}
