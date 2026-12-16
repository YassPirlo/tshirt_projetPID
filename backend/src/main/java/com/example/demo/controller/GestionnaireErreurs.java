package com.example.demo.controller;

import com.example.demo.dto.ErreurReponse;
import com.example.demo.service.AdresseInvalideException;
import com.example.demo.service.CommandeIntrouvableException;
import com.example.demo.service.CommandeNonPayableException;
import com.example.demo.service.EmailDejaUtiliseException;
import com.example.demo.service.LigneIntrouvableException;
import com.example.demo.service.MotDePasseIncorrectException;
import com.example.demo.service.MoyenPaiementInconnuException;
import com.example.demo.service.NonConnecteException;
import com.example.demo.service.PaiementIndisponibleException;
import com.example.demo.service.PaiementNonAboutiException;
import com.example.demo.service.PanierVideException;
import com.example.demo.service.ProduitIntrouvableException;
import com.example.demo.service.QuantiteInvalideException;
import com.example.demo.service.RechercheRueIndisponibleException;
import com.example.demo.service.TransporteurInconnuException;
import com.example.demo.service.TropDEssaisException;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// Traduit les exceptions en réponses HTTP, pour TOUS les controllers.
//
// Sans cette classe, EmailDejaUtiliseException remonterait jusqu'au serveur
// et sortirait en 500 Internal Server Error : le front afficherait « erreur
// serveur » là où le vrai problème est que l'email est déjà pris.
//
// Centralisé ici plutôt que répété dans chaque controller : les trois
// personnes qui écrivent US4 à US7 n'ont pas à s'occuper de ces deux cas.
@RestControllerAdvice
public class GestionnaireErreurs {

    // On n'utilise PAS exception.getMessage() ici. Ce message contient
    // l'email reçu, et renvoyer au client une chaîne construite à partir de
    // ce qu'il a envoyé est une mauvaise habitude. Un message fixe suffit,
    // et il correspond à ce que le front attend (voir Inscription.tsx).
    @ExceptionHandler(EmailDejaUtiliseException.class)
    public ResponseEntity<ErreurReponse> emailDejaUtilise(
            EmailDejaUtiliseException exception) {
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(new ErreurReponse("Un compte existe déjà avec cet email"));
    }

    // Changement de mot de passe avec un mot de passe actuel faux.
    // 400 et non 401 : la personne EST connectée, c'est la donnée saisie
    // qui est refusée. Le front réserve 401 à « session expirée ».
    @ExceptionHandler(MotDePasseIncorrectException.class)
    public ResponseEntity<ErreurReponse> motDePasseIncorrect(
            MotDePasseIncorrectException exception) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ErreurReponse("Mot de passe actuel incorrect"));
    }

    // Code postal inexistant, ville qui ne lui correspond pas, pays non
    // pris en charge. Le message est une phrase fixe d'AdresseService,
    // jamais une valeur envoyée par le client : on peut le renvoyer.
    @ExceptionHandler(AdresseInvalideException.class)
    public ResponseEntity<ErreurReponse> adresseInvalide(AdresseInvalideException exception) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ErreurReponse(exception.getMessage()));
    }

    // Sprint 3 : ajout au panier d'un produit qui n'existe pas
    @ExceptionHandler(ProduitIntrouvableException.class)
    public ResponseEntity<ErreurReponse> produitIntrouvable(ProduitIntrouvableException exception) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(new ErreurReponse("Ce produit n'existe pas"));
    }

    // Sprint 3 : modifier ou retirer une ligne qui n'est pas dans le panier
    // de la session (inexistante, ou celle d'un autre)
    @ExceptionHandler(LigneIntrouvableException.class)
    public ResponseEntity<ErreurReponse> ligneIntrouvable(LigneIntrouvableException exception) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(new ErreurReponse("Cette ligne n'est pas dans votre panier"));
    }

    // Sprint 3 : quantité d'une ligne du panier hors de 1 à 99. Le message
    // est une phrase fixe (bornes de LignePanier), on peut le renvoyer.
    @ExceptionHandler(QuantiteInvalideException.class)
    public ResponseEntity<ErreurReponse> quantiteInvalide(QuantiteInvalideException exception) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ErreurReponse(exception.getMessage()));
    }

    // Sprint 3 : commande demandée avec un panier vide
    @ExceptionHandler(PanierVideException.class)
    public ResponseEntity<ErreurReponse> panierVide(PanierVideException exception) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ErreurReponse("Votre panier est vide"));
    }

    // Sprint 3 : code de transporteur inconnu. Message fixe : on ne renvoie
    // pas le code reçu.
    @ExceptionHandler(TransporteurInconnuException.class)
    public ResponseEntity<ErreurReponse> transporteurInconnu(TransporteurInconnuException exception) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ErreurReponse("Mode de livraison inconnu"));
    }

    // Sprint 3 : commande inexistante, ou passée par quelqu'un d'autre.
    // Même réponse dans les deux cas : on ne révèle pas qu'un numéro existe.
    // Sprint 3 : commander, payer ou relire une commande sans être connecté.
    // Même message que GET /api/profil et GET /api/commandes pour un visiteur.
    @ExceptionHandler(NonConnecteException.class)
    public ResponseEntity<ErreurReponse> nonConnecte(NonConnecteException exception) {
        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(new ErreurReponse("Vous n'êtes pas connecté"));
    }

    @ExceptionHandler(CommandeIntrouvableException.class)
    public ResponseEntity<ErreurReponse> commandeIntrouvable(CommandeIntrouvableException exception) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(new ErreurReponse("Cette commande n'existe pas"));
    }

    // Sprint 3 : code de moyen de paiement inconnu. Message fixe.
    @ExceptionHandler(MoyenPaiementInconnuException.class)
    public ResponseEntity<ErreurReponse> moyenPaiementInconnu(MoyenPaiementInconnuException exception) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ErreurReponse("Moyen de paiement inconnu"));
    }

    // Sprint 3 : payer une commande déjà payée, expédiée ou annulée.
    // 409 Conflict : la demande est valide, mais pas dans l'état actuel.
    @ExceptionHandler(CommandeNonPayableException.class)
    public ResponseEntity<ErreurReponse> commandeNonPayable(CommandeNonPayableException exception) {
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(new ErreurReponse("Cette commande n'est plus en attente de paiement"));
    }

    // Sprint 3 : Stripe injoignable, ou clé absente ou refusée. 502 Bad
    // Gateway : c'est le service extérieur qui fait défaut, pas la demande.
    // Le détail est dans les logs du back (PasserelleStripe), pas ici.
    @ExceptionHandler(PaiementIndisponibleException.class)
    public ResponseEntity<ErreurReponse> paiementIndisponible(PaiementIndisponibleException exception) {
        return ResponseEntity
                .status(HttpStatus.BAD_GATEWAY)
                .body(new ErreurReponse("Le paiement est momentanément indisponible, réessayez plus tard"));
    }

    // Trop d'essais (connexion, suggestions de rues) : 429 Too Many
    // Requests. Retry-After dit au client combien de secondes attendre.
    @ExceptionHandler(TropDEssaisException.class)
    public ResponseEntity<ErreurReponse> tropDEssais(TropDEssaisException exception) {
        return ResponseEntity
                .status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(exception.attente().toSeconds()))
                .body(new ErreurReponse(exception.getMessage()));
    }

    // Suggestions de rues : Photon injoignable ou trop lent. 502 comme
    // pour Stripe ; le formulaire continue sans suggestions.
    @ExceptionHandler(RechercheRueIndisponibleException.class)
    public ResponseEntity<ErreurReponse> rechercheRueIndisponible(RechercheRueIndisponibleException exception) {
        return ResponseEntity
                .status(HttpStatus.BAD_GATEWAY)
                .body(new ErreurReponse("Les suggestions de rues sont momentanément indisponibles"));
    }

    // Sprint 3 : confirmation d'un paiement qui n'a pas abouti chez Stripe
    // (refusé, abandonné, montant différent). La personne peut réessayer.
    @ExceptionHandler(PaiementNonAboutiException.class)
    public ResponseEntity<ErreurReponse> paiementNonAbouti(PaiementNonAboutiException exception) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ErreurReponse("Le paiement n'a pas abouti"));
    }

    // Déclenché quand un @Valid échoue : champ vide, email mal formé, mot de
    // passe trop court. Spring répondrait déjà 400, mais avec un corps au
    // format ProblemDetail que le front ne sait pas lire. On le remet au
    // format {"message": "..."} attendu par envoyerJson().
    //
    // On ne renvoie que la PREMIÈRE erreur : les formulaires du front
    // affichent un seul message à la fois.
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErreurReponse> donneesInvalides(
            MethodArgumentNotValidException exception) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .map(erreur -> erreur.getDefaultMessage())
                .findFirst()
                .orElse("Données invalides");
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ErreurReponse(message));
    }
}
