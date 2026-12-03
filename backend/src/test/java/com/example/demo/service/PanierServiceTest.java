package com.example.demo.service;

import com.example.demo.model.LignePanier;
import com.example.demo.model.Panier;
import com.example.demo.model.Produit;
import com.example.demo.repository.PanierRepository;
import com.example.demo.repository.ProduitRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Étape 2 (US8, US9) : retrouver le bon panier.
// Loïc complète ce fichier en semaine 2 (ajout, quantité, ligne d'un autre
// panier).
@ExtendWith(MockitoExtension.class)
class PanierServiceTest {

    @Mock
    private PanierRepository panierRepository;

    @Mock
    private ProduitRepository produitRepository;

    @InjectMocks
    private PanierService panierService;

    @Test
    void unMembreRetrouveLePanierDeSonCompte() {
        Panier sien = new Panier(7L);
        when(panierRepository.findByUtilisateurId(7L)).thenReturn(Optional.of(sien));

        // Même si la session contient encore un ancien panier de visiteur
        assertThat(panierService.trouver(7L, 12L)).contains(sien);
        verify(panierRepository, never()).findById(any());
    }

    @Test
    void unVisiteurRetrouveLePanierDeSaSession() {
        Panier visiteur = new Panier(null);
        when(panierRepository.findById(12L)).thenReturn(Optional.of(visiteur));

        assertThat(panierService.trouver(null, 12L)).contains(visiteur);
    }

    @Test
    void unVisiteurSansPanierEnSessionNAPasDePanier() {
        assertThat(panierService.trouver(null, null)).isEmpty();
    }

    // Sécurité : un id de session qui désigne le panier d'un membre (déjà
    // rattaché à son compte) ne donne pas accès à ce panier.
    @Test
    void unVisiteurNAccedeJamaisAuPanierDUnMembre() {
        when(panierRepository.findById(12L)).thenReturn(Optional.of(new Panier(7L)));

        assertThat(panierService.trouver(null, 12L)).isEmpty();
    }

    @Test
    void unPanierSupprimeNEstPlusTrouve() {
        when(panierRepository.findById(12L)).thenReturn(Optional.empty());

        assertThat(panierService.trouver(null, 12L)).isEmpty();
    }

    @Test
    void trouverNeCreeJamaisDePanier() {
        panierService.trouver(null, null);

        verify(panierRepository, never()).save(any());
    }

    @Test
    void creeUnPanierAuPremierAjout() {
        when(panierRepository.findByUtilisateurId(7L)).thenReturn(Optional.empty());
        when(panierRepository.save(any(Panier.class))).thenAnswer(appel -> appel.getArgument(0));

        Panier cree = panierService.obtenirOuCreer(7L, null);

        assertThat(cree.getUtilisateurId()).isEqualTo(7L);
        assertThat(cree.getLignes()).isEmpty();
    }

    @Test
    void nEnCreePasDeuxiemeSiLePanierExiste() {
        Panier sien = new Panier(7L);
        when(panierRepository.findByUtilisateurId(7L)).thenReturn(Optional.of(sien));

        assertThat(panierService.obtenirOuCreer(7L, null)).isSameAs(sien);
        verify(panierRepository, never()).save(any());
    }

    // ---- Étape 3 : ajouter au panier ----

    private static Produit produit(Long id, String prix) {
        Produit produit = new Produit();
        ReflectionTestUtils.setField(produit, "id", id);
        ReflectionTestUtils.setField(produit, "prix", new BigDecimal(prix));
        return produit;
    }

    private void panierDuMembre7(Panier panier) {
        when(panierRepository.findByUtilisateurId(7L)).thenReturn(Optional.of(panier));
        when(panierRepository.saveAndFlush(panier)).thenReturn(panier);
    }

    @Test
    void ajouteUneLigneDeQuantite1() {
        Panier panier = new Panier(7L);
        panierDuMembre7(panier);
        when(produitRepository.findById(3L)).thenReturn(Optional.of(produit(3L, "21.99")));

        panierService.ajouter(7L, null, 3L);

        assertThat(panier.getLignes()).hasSize(1);
        assertThat(panier.getLignes().get(0).getQuantite()).isEqualTo(1);
    }

    @Test
    void unDeuxiemeAjoutAugmenteLaQuantite() {
        Panier panier = new Panier(7L);
        Produit bleu = produit(3L, "21.99");
        panier.getLignes().add(new LignePanier(panier, bleu, 1));
        panierDuMembre7(panier);
        when(produitRepository.findById(3L)).thenReturn(Optional.of(bleu));

        panierService.ajouter(7L, null, 3L);

        assertThat(panier.getLignes()).hasSize(1);
        assertThat(panier.getLignes().get(0).getQuantite()).isEqualTo(2);
        assertThat(panier.getLignes().get(0).getTotal()).isEqualByComparingTo("43.98");
    }

    @Test
    void refuseUnAjoutAuDelaDe99() {
        Panier panier = new Panier(7L);
        Produit bleu = produit(3L, "21.99");
        panier.getLignes().add(new LignePanier(panier, bleu, LignePanier.QUANTITE_MAX));
        when(panierRepository.findByUtilisateurId(7L)).thenReturn(Optional.of(panier));
        when(produitRepository.findById(3L)).thenReturn(Optional.of(bleu));

        assertThatThrownBy(() -> panierService.ajouter(7L, null, 3L))
                .isInstanceOf(QuantiteInvalideException.class);
        assertThat(panier.getLignes().get(0).getQuantite()).isEqualTo(99);
    }

    @Test
    void unProduitInconnuNeCreePasDePanier() {
        when(produitRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> panierService.ajouter(null, null, 999L))
                .isInstanceOf(ProduitIntrouvableException.class);
        verify(panierRepository, never()).save(any());
        verify(panierRepository, never()).saveAndFlush(any());
    }
}
