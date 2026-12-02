package com.example.demo.model;

import java.math.BigDecimal;

// Modes de livraison proposés (US11). C'est la SEULE source des frais de
// port : le front affiche ces valeurs (GET /api/livraison/transporteurs),
// mais le serveur les relit ici au moment de créer la commande, sans
// jamais croire un montant envoyé par le navigateur.
//
// En base, la colonne commande.transporteur contient le nom de la
// constante (BPOST_DOMICILE…) : ne pas renommer une constante sans
// mettre à jour les commandes existantes.
public enum Transporteur {

    BPOST_DOMICILE("bpost à domicile", new BigDecimal("4.95"), "2 à 3 jours ouvrables"),
    POINT_RELAIS("Point relais bpost", new BigDecimal("3.50"), "2 à 4 jours ouvrables"),
    RETRAIT("Retrait en magasin", new BigDecimal("0.00"), "dès le lendemain");

    private final String nom;
    private final BigDecimal frais;
    private final String delai;

    Transporteur(String nom, BigDecimal frais, String delai) {
        this.nom = nom;
        this.frais = frais;
        this.delai = delai;
    }

    // Le code envoyé et reçu par l'API, par exemple "BPOST_DOMICILE"
    public String getCode() {
        return name();
    }

    public String getNom() {
        return nom;
    }

    public BigDecimal getFrais() {
        return frais;
    }

    public String getDelai() {
        return delai;
    }
}
