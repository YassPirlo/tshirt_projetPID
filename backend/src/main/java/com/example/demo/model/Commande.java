package com.example.demo.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

// Correspond à la table "commande" de database/schema.sql (US10, US11).
//
// Une commande est une PHOTO prise au moment où elle est passée :
//  - l'adresse de livraison est copiée (changer son profil ensuite ne
//    modifie pas une commande déjà passée) ;
//  - chaque ligne copie le nom et le prix du produit (LigneCommande) ;
//  - les frais de port et les totaux sont calculés par le serveur.
//
// utilisateurId : le compte qui a passé la commande. Il n'est null que pour
// les anciennes commandes de test passées sans compte, avant que la
// connexion soit obligatoire ; personne ne peut plus les lire.
@Entity
public class Commande {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long utilisateurId;

    // Colonne "date_commande" : « date » est un mot réservé en SQL
    @Column(name = "date_commande", nullable = false)
    private LocalDateTime date;

    // Les enums sont stockés par leur NOM dans une colonne VARCHAR.
    // JdbcTypeCode(VARCHAR) : sans lui, Hibernate 6 attend une colonne de
    // type ENUM sur MySQL, et la vérification au démarrage (ddl-auto =
    // validate) refuse la table de schema.sql.
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 30)
    private StatutCommande statut;

    // ---- Adresse de livraison (copiée) ----
    @Column(nullable = false, length = 100)
    private String prenom;

    @Column(nullable = false, length = 100)
    private String nom;

    @Column(nullable = false)
    private String email;

    @Column(nullable = false)
    private String adresse;

    @Column(nullable = false, length = 10)
    private String codePostal;

    @Column(nullable = false, length = 100)
    private String ville;

    @Column(nullable = false, length = 2)
    private String pays;

    // ---- Livraison et montants (calculés par le serveur) ----
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 30)
    private Transporteur transporteur;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal sousTotal;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal fraisPort;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal total;

    // ---- Paiement (US10, semaines 2 et 3) ----
    // Choisi sur la page Paiement : vide tant que la commande n'est pas payée
    @Column(length = 30)
    private String moyenPaiement;

    // Identifiant du paiement chez Stripe (PaymentIntent)
    private String referencePaiement;

    @OneToMany(mappedBy = "commande", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<LigneCommande> lignes = new ArrayList<>();

    // Constructeur vide obligatoire pour Hibernate
    public Commande() {
    }

    // Nouvelle commande, en attente de paiement. Les lignes et les montants
    // sont ajoutés ensuite par CommandeService.
    public Commande(Long utilisateurId, String prenom, String nom, String email,
                    String adresse, String codePostal, String ville, String pays,
                    Transporteur transporteur) {
        this.utilisateurId = utilisateurId;
        // À la seconde près : la date est affichée et renvoyée par l'API,
        // inutile d'y garder des microsecondes
        this.date = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        this.statut = StatutCommande.EN_ATTENTE_PAIEMENT;
        this.prenom = prenom;
        this.nom = nom;
        this.email = email;
        this.adresse = adresse;
        this.codePostal = codePostal;
        this.ville = ville;
        this.pays = pays;
        this.transporteur = transporteur;
    }

    // Ajoute une ligne et recalcule les montants. Le sous-total est la
    // somme des lignes, les frais viennent du transporteur.
    public void ajouterLigne(LigneCommande ligne) {
        lignes.add(ligne);
        sousTotal = lignes.stream()
                .map(LigneCommande::getTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        fraisPort = transporteur.getFrais();
        total = sousTotal.add(fraisPort);
    }

    public Long getId() {
        return id;
    }

    public Long getUtilisateurId() {
        return utilisateurId;
    }

    public LocalDateTime getDate() {
        return date;
    }

    public StatutCommande getStatut() {
        return statut;
    }

    public void setStatut(StatutCommande statut) {
        this.statut = statut;
    }

    public String getPrenom() {
        return prenom;
    }

    public String getNom() {
        return nom;
    }

    public String getEmail() {
        return email;
    }

    public String getAdresse() {
        return adresse;
    }

    public String getCodePostal() {
        return codePostal;
    }

    public String getVille() {
        return ville;
    }

    public String getPays() {
        return pays;
    }

    public Transporteur getTransporteur() {
        return transporteur;
    }

    public BigDecimal getSousTotal() {
        return sousTotal;
    }

    public BigDecimal getFraisPort() {
        return fraisPort;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public String getMoyenPaiement() {
        return moyenPaiement;
    }

    public void setMoyenPaiement(String moyenPaiement) {
        this.moyenPaiement = moyenPaiement;
    }

    public String getReferencePaiement() {
        return referencePaiement;
    }

    public void setReferencePaiement(String referencePaiement) {
        this.referencePaiement = referencePaiement;
    }

    public List<LigneCommande> getLignes() {
        return lignes;
    }
}
