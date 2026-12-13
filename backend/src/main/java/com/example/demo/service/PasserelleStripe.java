package com.example.demo.service;

import com.example.demo.model.MoyenPaiement;

import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.param.PaymentIntentCreateParams;
import com.stripe.param.PaymentIntentCreateParams.AllowedPaymentMethodType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

// La SEULE classe du projet qui parle à Stripe (US10).
//
// Tout passe par ici pour deux raisons :
//  - les tests remplacent cette classe par un faux (@MockitoBean) : ils
//    n'appellent jamais Stripe et tournent sans clé ni internet ;
//  - si on change de prestataire, il n'y a qu'un fichier à réécrire.
//
// La clé secrète vient de STRIPE_SECRET_KEY (variable d'environnement ou
// backend/.env, voir application.properties et le README). Elle n'est
// jamais écrite dans le code, ni dans les logs.
@Component
public class PasserelleStripe {

    private static final Logger LOG = LoggerFactory.getLogger(PasserelleStripe.class);

    // null si aucune clé n'est configurée : le back démarre quand même
    // (catalogue, panier, commandes), seul le paiement par carte refuse.
    private final StripeClient client;

    public PasserelleStripe(@Value("${stripe.secret-key:}") String cleSecrete) {
        this.client = cleSecrete.isBlank() ? null : new StripeClient(cleSecrete);
    }

    // Crée un paiement chez Stripe pour une commande.
    //
    // Le montant est en CENTIMES (48,93 € -> 4893), comme l'exige Stripe.
    // Il est calculé par PaiementService à partir du total de la commande en
    // base : jamais un montant venu du navigateur.
    //
    // Un seul type de paiement autorisé par paiement : la carte, ou
    // Bancontact, selon ce que la personne a choisi sur la page.
    //
    // PaiementIndisponibleException (502) si aucune clé n'est configurée ou
    // si Stripe refuse ou ne répond pas.
    public IntentionPaiement creerPaiement(long montantCentimes, MoyenPaiement moyen, Long idCommande) {
        if (client == null) {
            LOG.warn("Paiement impossible : STRIPE_SECRET_KEY n'est pas configurée (voir le README)");
            throw new PaiementIndisponibleException();
        }
        PaymentIntentCreateParams parametres = PaymentIntentCreateParams.builder()
                .setAmount(montantCentimes)
                .setCurrency("eur")
                .addAllowedPaymentMethodType(typeStripe(moyen))
                .setDescription("Commande FACE n° " + idCommande)
                // Retrouver la commande depuis le tableau de bord Stripe
                .putMetadata("commande_id", String.valueOf(idCommande))
                .build();
        try {
            PaymentIntent paiement = client.v1().paymentIntents().create(parametres);
            return new IntentionPaiement(paiement.getId(), paiement.getClientSecret());
        } catch (StripeException exception) {
            // Le message de Stripe ne contient pas la clé : on peut le logger
            LOG.warn("Stripe a refusé de créer le paiement de la commande {} : {}",
                    idCommande, exception.getMessage());
            throw new PaiementIndisponibleException();
        }
    }

    // Relit un paiement chez Stripe (étape 11), pour que le serveur vérifie
    // lui-même qu'il a abouti : on ne croit jamais le navigateur sur parole.
    //
    // PaiementIndisponibleException (502) si aucune clé n'est configurée ou
    // si Stripe ne répond pas.
    public EtatPaiement lirePaiement(String idPaiement) {
        if (client == null) {
            LOG.warn("Paiement impossible : STRIPE_SECRET_KEY n'est pas configurée (voir le README)");
            throw new PaiementIndisponibleException();
        }
        try {
            PaymentIntent paiement = client.v1().paymentIntents().retrieve(idPaiement);
            // Montant réellement encaissé : 0 tant que le paiement n'a pas abouti
            Long recu = paiement.getAmountReceived();
            return new EtatPaiement(
                    paiement.getStatus(),
                    recu == null ? 0 : recu,
                    paiement.getCurrency(),
                    paiement.getMetadata() == null ? null : paiement.getMetadata().get("commande_id"));
        } catch (StripeException exception) {
            LOG.warn("Impossible de relire le paiement {} chez Stripe : {}",
                    idPaiement, exception.getMessage());
            throw new PaiementIndisponibleException();
        }
    }

    private static AllowedPaymentMethodType typeStripe(MoyenPaiement moyen) {
        return switch (moyen) {
            case CARTE_CREDIT, CARTE_DEBIT -> AllowedPaymentMethodType.CARD;
            case BANCONTACT -> AllowedPaymentMethodType.BANCONTACT;
            // PaiementService ne nous appelle que pour les moyens viaStripe
            default -> throw new IllegalArgumentException(moyen + " ne passe pas par Stripe");
        };
    }
}
