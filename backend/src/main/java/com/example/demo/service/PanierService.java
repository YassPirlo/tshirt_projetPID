package com.example.demo.service;

import com.example.demo.model.LignePanier;
import com.example.demo.model.Panier;
import com.example.demo.model.Produit;
import com.example.demo.repository.LignePanierRepository;
import com.example.demo.repository.PanierRepository;
import com.example.demo.repository.ProduitRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

// Panier (US8, US9). Étape 2 : retrouver le bon panier. Étape 3 : ajouter.
// Étape 4 : modifier la quantité, retirer une ligne.
// Étape 5 : garder le panier du visiteur à la connexion et à l'inscription.
//
// Le service ne connaît pas HTTP : le controller lit la session
// (SessionUtilisateur, SessionPanier) et lui passe les deux ids.
//  - idUtilisateur : le compte connecté, ou null pour un visiteur ;
//  - idPanierVisiteur : l'id gardé dans la session, ou null.
@Service
public class PanierService {

    private final PanierRepository panierRepository;
    private final ProduitRepository produitRepository;
    private final LignePanierRepository lignePanierRepository;

    public PanierService(PanierRepository panierRepository,
                         ProduitRepository produitRepository,
                         LignePanierRepository lignePanierRepository) {
        this.panierRepository = panierRepository;
        this.produitRepository = produitRepository;
        this.lignePanierRepository = lignePanierRepository;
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

    // US8 : change la quantité d'une ligne et renvoie le panier à jour.
    // Erreurs : QuantiteInvalideException hors de 1 à 99 (400),
    // LigneIntrouvableException si la ligne n'est pas dans CE panier (404).
    @Transactional
    public Panier modifierQuantite(Long idUtilisateur, Long idPanierVisiteur,
                                   Long ligneId, int quantite) {
        if (quantite < LignePanier.QUANTITE_MIN || quantite > LignePanier.QUANTITE_MAX) {
            throw new QuantiteInvalideException();
        }
        LignePanier ligne = ligneDuPanier(idUtilisateur, idPanierVisiteur, ligneId);
        ligne.setQuantite(quantite);
        return panierRepository.saveAndFlush(ligne.getPanier());
    }

    // US8 : retire une ligne et renvoie le panier à jour (vide s'il ne
    // restait qu'elle : le panier lui-même est gardé).
    // Erreur : LigneIntrouvableException si la ligne n'est pas dans CE panier (404).
    @Transactional
    public Panier retirer(Long idUtilisateur, Long idPanierVisiteur, Long ligneId) {
        LignePanier ligne = ligneDuPanier(idUtilisateur, idPanierVisiteur, ligneId);
        Panier panier = ligne.getPanier();
        // orphanRemoval : la retirer de la liste la supprime en base
        panier.getLignes().remove(ligne);
        return panierRepository.saveAndFlush(panier);
    }

    // La ligne, cherchée UNIQUEMENT dans le panier de la session. Pas de
    // panier, ligne inexistante ou ligne d'un autre panier : même 404.
    private LignePanier ligneDuPanier(Long idUtilisateur, Long idPanierVisiteur, Long ligneId) {
        Panier panier = trouver(idUtilisateur, idPanierVisiteur)
                .orElseThrow(LigneIntrouvableException::new);
        return lignePanierRepository.findByIdAndPanier_Id(ligneId, panier.getId())
                .orElseThrow(LigneIntrouvableException::new);
    }

    // US8 : le visiteur se connecte (ou s'inscrit). Son panier n'est pas
    // perdu :
    //  - pas de panier de visiteur : rien à faire ;
    //  - le membre n'a pas encore de panier : celui du visiteur devient le
    //    sien ;
    //  - le membre a déjà un panier (rempli lors d'une visite précédente) :
    //    les deux sont FUSIONNÉS. Même produit : quantités additionnées,
    //    sans dépasser 99. Les autres produits sont ajoutés. Le panier du
    //    visiteur est ensuite supprimé.
    //
    // À appeler AVANT SessionUtilisateur.ouvrir() pour lire l'id du panier
    // dans la session (ouvrir() la détruit), ou juste après avec l'id lu avant.
    @Transactional
    public void rattacher(Long idPanierVisiteur, Long idUtilisateur) {
        if (idPanierVisiteur == null || idUtilisateur == null) {
            return;
        }
        Panier visiteur = trouver(null, idPanierVisiteur).orElse(null);
        if (visiteur == null) {
            return;
        }

        Panier membre = panierRepository.findByUtilisateurId(idUtilisateur).orElse(null);
        if (membre == null) {
            visiteur.setUtilisateurId(idUtilisateur);
            panierRepository.save(visiteur);
            return;
        }

        for (LignePanier ligne : visiteur.getLignes()) {
            membre.ligneDuProduit(ligne.getProduit().getId()).ifPresentOrElse(
                    existante -> existante.setQuantite(Math.min(
                            existante.getQuantite() + ligne.getQuantite(),
                            LignePanier.QUANTITE_MAX)),
                    () -> membre.getLignes().add(
                            new LignePanier(membre, ligne.getProduit(), ligne.getQuantite())));
        }
        panierRepository.save(membre);
        panierRepository.delete(visiteur);
    }

    // Vide le panier de la session (toutes ses lignes), une fois la commande
    // payée (US10). Le panier lui-même est gardé : vide, il est réutilisé au
    // prochain ajout. Rien à faire si la session n'a pas de panier.
    @Transactional
    public void vider(Long idUtilisateur, Long idPanierVisiteur) {
        trouver(idUtilisateur, idPanierVisiteur).ifPresent(panier -> {
            panier.getLignes().clear();
            panierRepository.save(panier);
        });
    }
}
