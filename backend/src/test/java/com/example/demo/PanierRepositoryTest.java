package com.example.demo;

import com.example.demo.model.LignePanier;
import com.example.demo.model.Panier;
import com.example.demo.repository.LignePanierRepository;
import com.example.demo.repository.PanierRepository;
import com.example.demo.repository.ProduitRepository;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Étape 2 (US8, US9) : les entités du panier sur une vraie base (H2), avec
// les produits de donnees-test.sql. Vérifie ce qu'un test avec Mockito ne
// peut pas voir : les contraintes et les requêtes générées par Spring Data.
// @Transactional : tout est annulé à la fin de chaque test.
@SpringBootTest
@Transactional
@Sql("/donnees-test.sql")
class PanierRepositoryTest {

    @Autowired
    private PanierRepository panierRepository;

    @Autowired
    private LignePanierRepository lignePanierRepository;

    @Autowired
    private ProduitRepository produitRepository;

    @Autowired
    private EntityManager entityManager;

    // Enregistre un panier avec une ligne du produit donné
    private Panier panierAvec(Long utilisateurId, long produitId, int quantite) {
        Panier panier = new Panier(utilisateurId);
        panier.getLignes().add(
                new LignePanier(panier, produitRepository.findById(produitId).orElseThrow(), quantite));
        return panierRepository.saveAndFlush(panier);
    }

    @Test
    void enregistreUnPanierEtSesLignesEnCascade() {
        Panier panier = panierAvec(null, 3L, 2);
        entityManager.clear();

        Panier relu = panierRepository.findById(panier.getId()).orElseThrow();
        assertThat(relu.getLignes()).hasSize(1);
        LignePanier ligne = relu.getLignes().get(0);
        assertThat(ligne.getProduit().getNom()).isEqualTo("T-shirt bleu");
        // Prix relu dans la table produit : 2 × 21,99
        assertThat(ligne.getTotal()).isEqualByComparingTo(new BigDecimal("43.98"));
    }

    // Sur H2, utilisateur_id n'a pas de clé étrangère (l'entité garde un
    // simple Long) : un id de compte fictif suffit pour ce test.
    @Test
    void retrouveLePanierDUnMembre() {
        Panier sien = panierAvec(7L, 1L, 1);

        assertThat(panierRepository.findByUtilisateurId(7L))
                .map(Panier::getId).contains(sien.getId());
        assertThat(panierRepository.findByUtilisateurId(8L)).isEmpty();
    }

    @Test
    void unProduitNApparaitQuUneFoisParPanier() {
        Panier panier = panierAvec(null, 1L, 1);
        panier.getLignes().add(
                new LignePanier(panier, produitRepository.findById(1L).orElseThrow(), 1));

        assertThatThrownBy(() -> panierRepository.saveAndFlush(panier))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    @Test
    void neTrouvePasLaLigneDUnAutrePanier() {
        Panier mien = panierAvec(null, 1L, 1);
        Panier autre = panierAvec(null, 2L, 1);
        Long ligneDeLAutre = autre.getLignes().get(0).getId();

        assertThat(lignePanierRepository.findByIdAndPanier_Id(ligneDeLAutre, mien.getId())).isEmpty();
        assertThat(lignePanierRepository.findByIdAndPanier_Id(ligneDeLAutre, autre.getId())).isPresent();
    }

    @Test
    void retirerUneLigneDeLaListeLaSupprimeEnBase() {
        Panier panier = panierAvec(null, 1L, 1);
        Long idLigne = panier.getLignes().get(0).getId();

        panier.getLignes().clear();
        panierRepository.saveAndFlush(panier);

        assertThat(lignePanierRepository.findById(idLigne)).isEmpty();
    }
}
