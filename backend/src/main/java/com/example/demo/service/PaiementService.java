package com.example.demo.service;

import com.example.demo.model.Commande;
import com.example.demo.model.MoyenPaiement;
import com.example.demo.model.StatutCommande;
import com.example.demo.repository.CommandeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Set;

// Paiement d'une commande (US10). Étape 9 : démarrer le paiement.
// Étape 11 : confirmer un paiement par carte ou Bancontact.
//
// Comme les autres services, il ne connaît pas HTTP : le controller lui
// passe le compte connecté (ou null), les commandes de la session visiteur
// et le panier de la session visiteur (ou null).
@Service
public class PaiementService {

    private static final Logger LOG = LoggerFactory.getLogger(PaiementService.class);

    private final CommandeService commandeService;
    private final CommandeRepository commandeRepository;
    private final PanierService panierService;
    private final PasserelleStripe passerelleStripe;

    public PaiementService(CommandeService commandeService,
                           CommandeRepository commandeRepository,
                           PanierService panierService,
                           PasserelleStripe passerelleStripe) {
        this.commandeService = commandeService;
        this.commandeRepository = commandeRepository;
        this.panierService = panierService;
        this.passerelleStripe = passerelleStripe;
    }

    // Résultat : la commande, et pour la carte et Bancontact le clientSecret
    // dont le navigateur a besoin pour finir le paiement chez Stripe.
    public record Resultat(Commande commande, String clientSecret) {
    }

    // Démarre le paiement de la commande avec le moyen choisi.
    //
    //  - Carte, Bancontact : crée le paiement chez Stripe, du TOTAL DE LA
    //    COMMANDE EN BASE (jamais un montant envoyé par le navigateur). La
    //    commande reste EN_ATTENTE_PAIEMENT : elle ne passera PAYEE qu'à la
    //    confirmation, quand le serveur aura vérifié le paiement chez Stripe
    //    (étape 11). Le panier n'est pas encore vidé.
    //  - PayPal, virement, Paysafecard : paiement simulé, la commande passe
    //    PAYEE tout de suite et le panier est vidé.
    //
    // Erreurs (GestionnaireErreurs) :
    //  - CommandeIntrouvableException (404) : pas de commande accessible à
    //    cette session (la règle est dans CommandeService.trouverAccessible) ;
    //  - MoyenPaiementInconnuException (400) ;
    //  - CommandeNonPayableException (409) : plus en attente de paiement ;
    //  - PaiementIndisponibleException (502) : Stripe ne répond pas.
    @Transactional
    public Resultat payer(Long idCommande, String codeMoyen, Long idUtilisateur,
                          Set<Long> idsCommandesVisiteur, Long idPanierVisiteur) {
        Commande commande = commandeService
                .trouverAccessible(idCommande, idUtilisateur, idsCommandesVisiteur)
                .orElseThrow(CommandeIntrouvableException::new);
        MoyenPaiement moyen = MoyenPaiement.depuisCode(codeMoyen)
                .orElseThrow(MoyenPaiementInconnuException::new);
        if (commande.getStatut() != StatutCommande.EN_ATTENTE_PAIEMENT) {
            throw new CommandeNonPayableException();
        }

        commande.setMoyenPaiement(moyen.getCode());
        if (moyen.isViaStripe()) {
            IntentionPaiement intention = passerelleStripe.creerPaiement(
                    enCentimes(commande.getTotal()), moyen, commande.getId());
            // Gardée pour relire CE paiement chez Stripe à la confirmation.
            // Si la personne recommence (autre moyen, page rechargée), un
            // nouveau paiement est créé et remplace celui-ci.
            commande.setReferencePaiement(intention.id());
            return new Resultat(commandeRepository.save(commande), intention.clientSecret());
        }

        commande.setReferencePaiement(null);
        commande.setStatut(StatutCommande.PAYEE);
        panierService.vider(idUtilisateur, idPanierVisiteur);
        return new Resultat(commandeRepository.save(commande), null);
    }

    // Confirme un paiement par carte ou Bancontact, quand Stripe a renvoyé
    // la personne sur le site.
    //
    // Le serveur ne croit pas le navigateur : il relit chez Stripe LE
    // paiement dont il a gardé la référence dans la commande (étape 9),
    // jamais un identifiant envoyé par le navigateur. Il vérifie que :
    //  - le paiement a abouti (statut "succeeded") ;
    //  - le montant encaissé est le total de la commande, en euros ;
    //  - le paiement a bien été créé pour cette commande.
    // Alors seulement la commande passe PAYEE et le panier est vidé.
    //
    // Déjà PAYEE : renvoie la commande telle quelle. La page de retour peut
    // être rechargée sans erreur.
    //
    // Erreurs : CommandeIntrouvableException (404), CommandeNonPayableException
    // (409, expédiée ou annulée), PaiementNonAboutiException (400),
    // PaiementIndisponibleException (502, Stripe ne répond pas).
    @Transactional
    public Commande confirmer(Long idCommande, Long idUtilisateur,
                              Set<Long> idsCommandesVisiteur, Long idPanierVisiteur) {
        Commande commande = commandeService
                .trouverAccessible(idCommande, idUtilisateur, idsCommandesVisiteur)
                .orElseThrow(CommandeIntrouvableException::new);
        if (commande.getStatut() == StatutCommande.PAYEE) {
            return commande;
        }
        if (commande.getStatut() != StatutCommande.EN_ATTENTE_PAIEMENT) {
            throw new CommandeNonPayableException();
        }
        // Aucun paiement Stripe démarré pour cette commande
        if (commande.getReferencePaiement() == null) {
            throw new PaiementNonAboutiException();
        }

        EtatPaiement etat = passerelleStripe.lirePaiement(commande.getReferencePaiement());
        if (!etat.estReussi()) {
            throw new PaiementNonAboutiException();
        }
        long attendu = enCentimes(commande.getTotal());
        if (etat.montantCentimes() != attendu || !"eur".equals(etat.devise())
                || !String.valueOf(commande.getId()).equals(etat.idCommande())) {
            // Ne devrait jamais arriver : à examiner si c'est dans les logs
            LOG.warn("Paiement {} refusé pour la commande {} : {} {} reçus pour {} attendus (commande notée : {})",
                    commande.getReferencePaiement(), commande.getId(), etat.montantCentimes(),
                    etat.devise(), attendu, etat.idCommande());
            throw new PaiementNonAboutiException();
        }

        commande.setStatut(StatutCommande.PAYEE);
        panierService.vider(idUtilisateur, idPanierVisiteur);
        return commandeRepository.save(commande);
    }

    // 48.93 -> 4893. Les totaux ont toujours 2 décimales (DECIMAL(10,2)) :
    // longValueExact() lèverait une erreur plutôt que d'arrondir en silence.
    static long enCentimes(BigDecimal montant) {
        return montant.movePointRight(2).longValueExact();
    }
}
