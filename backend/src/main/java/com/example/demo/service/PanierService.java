package com.example.demo.service;

import com.example.demo.model.Panier;
import com.example.demo.repository.PanierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

// Panier (US8, US9). Étape 2 : retrouver le bon panier.
//
// Le service ne connaît pas HTTP : le controller lit la session
// (SessionUtilisateur, SessionPanier) et lui passe les deux ids.
//  - idUtilisateur : le compte connecté, ou null pour un visiteur ;
//  - idPanierVisiteur : l'id gardé dans la session, ou null.
@Service
public class PanierService {

    private final PanierRepository panierRepository;

    public PanierService(PanierRepository panierRepository) {
        this.panierRepository = panierRepository;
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
}
