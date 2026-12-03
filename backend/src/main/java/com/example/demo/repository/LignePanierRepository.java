package com.example.demo.repository;

import com.example.demo.model.LignePanier;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

// Donne findById(), save(), delete()... pour la table ligne_panier
public interface LignePanierRepository extends JpaRepository<LignePanier, Long> {

    // Une ligne, mais SEULEMENT si elle est dans le panier donné.
    // Étape 4 (US8) : modifier ou retirer une ligne qui n'est pas dans le
    // panier de la session répond 404. Personne ne peut toucher au panier
    // d'un autre en devinant un numéro de ligne.
    Optional<LignePanier> findByIdAndPanier_Id(Long id, Long panierId);
}
