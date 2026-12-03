package com.example.demo.service;

import com.example.demo.model.LignePanier;
import com.example.demo.model.Panier;
import com.example.demo.model.Produit;
import com.example.demo.repository.PanierRepository;
import com.example.demo.repository.ProduitRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

// Panier (US8, US9). Étape 2 : retrouver le bon panier. Étape 3 : ajouter.
//
// Le service ne connaît pas HTTP : le controller lit la session
// (SessionUtilisateur, SessionPanier) et lui passe les deux ids.
//  - idUtilisateur : le compte connecté, ou null pour un visiteur ;
//  - idPanierVisiteur : l'id gardé dans la session, ou null.
@Service
public class PanierService {

    private final PanierRepository panierRepository;
    private final ProduitRepository produitRepository;

    public PanierService(PanierRepository panierRepository,
                         ProduitRepository produitRepository) {
        this.panierRepository = panierRepository;
        this.produitRepository = produitRepository;
    }

    // Le panier actuel, sans jamais en créer un : un simple GET /api/panier
    // ne doit pas remplir la base de paniers vides.
    //
    // Membre connecté : le panier de son compte, toujours.
    // Visiteur : le panier de la session, mais seulement s'il existe encore
    // ET n'appartient à aucun compte. Un id de session périmé (panier
    // rattaché à un compte, ou supprimé) ne donne donc jamais accès au
    // panier de quelqu'un d'autre.
    @Transactional(readOnly = true)
    public Optional<Panier> trouver(Long idUtilisateur, Long idPanierVisiteur) {
        if (idUtilisateur != null) {
            return panierRepository.findByUtilisateurId(idUtilisateur);
        }
        if (idPanierVisiteur == null) {
            return Optional.empty();
        }
        return panierRepository.findById(idPanierVisiteur)
                .filter(panier -> panier.getUtilisateurId() == null);
    }

    // Le panier actuel, créé s'il n'existe pas encore (premier ajout).
    // Pour un visiteur, le controller doit ensuite garder son id dans la
    // session (SessionPanier.memoriser), sinon il le perd à l'appel suivant.
    @Transactional
    public Panier obtenirOuCreer(Long idUtilisateur, Long idPanierVisiteur) {
        return trouver(idUtilisateur, idPanierVisiteur)
                .orElseGet(() -> panierRepository.save(new Panier(idUtilisateur)));
    }

    // US9 : ajoute un produit au panier et renvoie le panier à jour.
    //  - produit déjà présent : sa quantité augmente de 1 ;
    //  - sinon : nouvelle ligne, quantité 1.
    //
    // Le produit est vérifié AVANT de créer le panier : un id inventé ne
    // laisse pas un panier vide derrière lui.
    //
    // Erreurs : ProduitIntrouvableException (404), QuantiteInvalideException
    // si la ligne est déjà à 99 (400).
    @Transactional
    public Panier ajouter(Long idUtilisateur, Long idPanierVisiteur, Long produitId) {
        Produit produit = produitRepository.findById(produitId)
                .orElseThrow(ProduitIntrouvableException::new);
        Panier panier = obtenirOuCreer(idUtilisateur, idPanierVisiteur);

        panier.ligneDuProduit(produitId).ifPresentOrElse(
                ligne -> {
                    if (ligne.getQuantite() >= LignePanier.QUANTITE_MAX) {
                        throw new QuantiteInvalideException();
                    }
                    ligne.setQuantite(ligne.getQuantite() + 1);
                },
                () -> panier.getLignes().add(new LignePanier(panier, produit, 1)));

        // saveAndFlush : la nouvelle ligne reçoit son id tout de suite, et
        // le front en a besoin pour la modifier ou la retirer ensuite.
        return panierRepository.saveAndFlush(panier);
    }
}
