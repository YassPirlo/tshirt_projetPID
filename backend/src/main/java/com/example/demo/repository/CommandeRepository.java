package com.example.demo.repository;

import com.example.demo.model.Commande;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

// Donne findById(), save()... pour la table commande
public interface CommandeRepository extends JpaRepository<Commande, Long> {

    // Les commandes d'un membre, les plus récentes d'abord.
    // Pour la page « Mes commandes » de Lauryne (GET /api/commandes).
    List<Commande> findByUtilisateurIdOrderByDateDesc(Long utilisateurId);
}
