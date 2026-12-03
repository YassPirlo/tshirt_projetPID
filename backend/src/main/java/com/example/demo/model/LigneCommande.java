package com.example.demo.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import java.math.BigDecimal;

// Correspond à la table "ligne_commande" de database/schema.sql (US11).
//
// Le nom et le prix sont COPIÉS du produit au moment de la commande : si
// le prix change ensuite, ou si le produit est retiré de la boutique, la
// commande reste exacte. produitId garde seulement le lien vers la fiche
// (il devient null si le produit est supprimé).
@Entity
public class LigneCommande {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "commande_id")
    private Commande commande;

    private Long produitId;

    @Column(nullable = false, length = 100)
    private String nom;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal prixUnitaire;

    @Column(nullable = false)
    private int quantite;

    // Constructeur vide obligatoire pour Hibernate
    public LigneCommande() {
    }

    // Copie une ligne du panier : nom et prix du produit À CET INSTANT
    public LigneCommande(Commande commande, LignePanier lignePanier) {
        Produit produit = lignePanier.getProduit();
        this.commande = commande;
        this.produitId = produit.getId();
        this.nom = produit.getNom();
        this.prixUnitaire = produit.getPrix();
        this.quantite = lignePanier.getQuantite();
    }

    // Prix copié × quantité, en BigDecimal
    public BigDecimal getTotal() {
        return prixUnitaire.multiply(BigDecimal.valueOf(quantite));
    }

    public Long getId() {
        return id;
    }

    public Commande getCommande() {
        return commande;
    }

    public Long getProduitId() {
        return produitId;
    }

    public String getNom() {
        return nom;
    }

    public BigDecimal getPrixUnitaire() {
        return prixUnitaire;
    }

    public int getQuantite() {
        return quantite;
    }
}
