package com.example.demo.service;

import com.example.demo.dto.AdresseLivraison;
import com.example.demo.dto.CommandeRequete;
import com.example.demo.model.Commande;
import com.example.demo.model.LigneCommande;
import com.example.demo.model.LignePanier;
import com.example.demo.model.Panier;
import com.example.demo.model.Transporteur;
import com.example.demo.repository.CommandeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Optional;

// Commandes (US11). Étape 6 : créer une commande à partir du panier.
// Étape 7 : qui a le droit de voir (et payer) une commande.
//
// Comme PanierService, il ne connaît pas HTTP : le controller lui passe
// l'id du compte connecté. Seuls les membres commandent : le controller
// répond 401 à un visiteur avant d'arriver ici.
@Service
public class CommandeService {

    private final CommandeRepository commandeRepository;
    private final PanierService panierService;
    private final AdresseService adresseService;

    public CommandeService(CommandeRepository commandeRepository,
                           PanierService panierService,
                           AdresseService adresseService) {
        this.commandeRepository = commandeRepository;
        this.panierService = panierService;
        this.adresseService = adresseService;
    }

    // Crée la commande, EN_ATTENTE_PAIEMENT, à partir du panier actuel.
    //
    // Tout vient du serveur : les articles (le panier du compte), leurs
    // noms et prix (la table produit, copiés dans la commande), les frais de
    // port (l'enum Transporteur) et les totaux.
    //
    // Le panier n'est PAS vidé ici : il ne le sera qu'une fois la commande
    // payée. Un paiement raté ne fait donc rien perdre.
    //
    // Erreurs (400 par GestionnaireErreurs) : PanierVideException,
    // TransporteurInconnuException, AdresseInvalideException.
    @Transactional
    public Commande creer(Long idUtilisateur, CommandeRequete requete) {
        if (idUtilisateur == null) {
            throw new NonConnecteException();
        }
        Panier panier = panierService.trouver(idUtilisateur, null)
                .filter(trouve -> !trouve.getLignes().isEmpty())
                .orElseThrow(PanierVideException::new);
        Transporteur transporteur = transporteur(requete.transporteur());
        AdresseLivraison adresse = requete.adresseLivraison();
        adresseService.verifier(adresse.pays(), adresse.codePostal(), adresse.ville());
        adresseService.verifierRue(adresse.adresse(), adresse.codePostal());

        Commande commande = new Commande(idUtilisateur,
                adresse.prenom().trim(), adresse.nom().trim(), adresse.email().trim(),
                adresse.adresse().trim(), adresse.codePostal().trim(), adresse.ville().trim(),
                adresse.pays(), transporteur);
        for (LignePanier lignePanier : panier.getLignes()) {
            commande.ajouterLigne(new LigneCommande(commande, lignePanier));
        }
        return commandeRepository.save(commande);
    }

    // "BPOST_DOMICILE" -> Transporteur.BPOST_DOMICILE, sinon 400.
    // On compare aux constantes plutôt que d'appeler valueOf() et
    // d'attraper son exception : un code inconnu est un cas normal ici.
    private static Transporteur transporteur(String code) {
        return Arrays.stream(Transporteur.values())
                .filter(transporteur -> transporteur.getCode().equals(code))
                .findFirst()
                .orElseThrow(TransporteurInconnuException::new);
    }

    // La commande, SEULEMENT si elle appartient au membre connecté.
    // Sinon Optional.empty(), et le controller répond 404 : comme pour une
    // commande qui n'existe pas, pour ne pas révéler qu'un numéro existe.
    //
    // À utiliser par TOUTES les routes qui reçoivent un id de commande :
    // lecture (CommandeLectureController, Lauryne) et paiement. La règle
    // est écrite une seule fois, ici.
    @Transactional(readOnly = true)
    //
    // Une ancienne commande sans compte (utilisateur_id vide, passée avant
    // que la connexion soit obligatoire) n'est plus accessible à personne.
    public Optional<Commande> trouverAccessible(Long idCommande, Long idUtilisateur) {
        if (idUtilisateur == null) {
            return Optional.empty();
        }
        return commandeRepository.findById(idCommande)
                .filter(commande -> idUtilisateur.equals(commande.getUtilisateurId()));
    }
}
