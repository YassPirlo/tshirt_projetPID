package com.example.demo.repository;

import com.example.demo.model.Panier;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

// Donne findById(), save(), delete()... pour la table panier
public interface PanierRepository extends JpaRepository<Panier, Long> {

    // Le panier d'un membre (au plus un : colonne UNIQUE)
    Optional<Panier> findByUtilisateurId(Long utilisateurId);
}
