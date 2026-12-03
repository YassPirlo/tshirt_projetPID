package com.example.demo.service;

import com.example.demo.model.LignePanier;
import com.example.demo.model.Panier;
import com.example.demo.model.Produit;
import com.example.demo.repository.LignePanierRepository;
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

    @Mock
    private LignePanierRepository lignePanierRepository;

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

    // ---- Étape 4 : modifier la quantité, retirer une ligne ----

    // Le panier 5 du membre 7, avec une ligne 12 (T-shirt bleu, quantité 1)
    private LignePanier ligne12DuPanierDuMembre7() {
        Panier panier = new Panier(7L);
        ReflectionTestUtils.setField(panier, "id", 5L);
        LignePanier ligne = new LignePanier(panier, produit(3L, "21.99"), 1);
        ReflectionTestUtils.setField(ligne, "id", 12L);
        panier.getLignes().add(ligne);
        when(panierRepository.findByUtilisateurId(7L)).thenReturn(Optional.of(panier));
        return ligne;
    }

    @Test
    void modifieLaQuantite() {
        LignePanier ligne = ligne12DuPanierDuMembre7();
        when(lignePanierRepository.findByIdAndPanier_Id(12L, 5L)).thenReturn(Optional.of(ligne));

        panierService.modifierQuantite(7L, null, 12L, 4);

        assertThat(ligne.getQuantite()).isEqualTo(4);
    }

    @Test
    void refuseUneQuantiteHorsBornesSansRienChercher() {
        assertThatThrownBy(() -> panierService.modifierQuantite(7L, null, 12L, 0))
                .isInstanceOf(QuantiteInvalideException.class);
        assertThatThrownBy(() -> panierService.modifierQuantite(7L, null, 12L, 100))
                .isInstanceOf(QuantiteInvalideException.class);
        verify(lignePanierRepository, never()).findByIdAndPanier_Id(any(), any());
    }

    // Semaine 2 (Loïc) : les bornes elles-mêmes sont autorisées
    @Test
    void accepteLesQuantites1Et99() {
        LignePanier ligne = ligne12DuPanierDuMembre7();
        when(lignePanierRepository.findByIdAndPanier_Id(12L, 5L)).thenReturn(Optional.of(ligne));

        panierService.modifierQuantite(7L, null, 12L, 99);
        assertThat(ligne.getQuantite()).isEqualTo(99);

        panierService.modifierQuantite(7L, null, 12L, 1);
        assertThat(ligne.getQuantite()).isEqualTo(1);
    }

    // Semaine 2 (Loïc) : même règle que pour retirer, mais pour modifier.
    // La ligne de l'autre panier n'est pas touchée.
    @Test
    void modifierUneLigneDUnAutrePanierEstIntrouvable() {
        LignePanier ligne = ligne12DuPanierDuMembre7();
        when(lignePanierRepository.findByIdAndPanier_Id(40L, 5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> panierService.modifierQuantite(7L, null, 40L, 3))
                .isInstanceOf(LigneIntrouvableException.class);
        assertThat(ligne.getQuantite()).isEqualTo(1);
        verify(panierRepository, never()).saveAndFlush(any());
    }

    @Test
    void uneLigneDUnAutrePanierEstIntrouvable() {
        ligne12DuPanierDuMembre7();
        // La ligne 40 existe peut-être, mais pas dans le panier 5
        when(lignePanierRepository.findByIdAndPanier_Id(40L, 5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> panierService.retirer(7L, null, 40L))
                .isInstanceOf(LigneIntrouvableException.class);
    }

    @Test
    void sansPanierLaLigneEstIntrouvable() {
        assertThatThrownBy(() -> panierService.retirer(null, null, 12L))
                .isInstanceOf(LigneIntrouvableException.class);
    }

    @Test
    void retireLaLigneDuPanier() {
        LignePanier ligne = ligne12DuPanierDuMembre7();
        when(lignePanierRepository.findByIdAndPanier_Id(12L, 5L)).thenReturn(Optional.of(ligne));
        when(panierRepository.saveAndFlush(ligne.getPanier())).thenReturn(ligne.getPanier());

        Panier panier = panierService.retirer(7L, null, 12L);

        assertThat(panier.getLignes()).isEmpty();
    }

    // ---- Étape 5 : garder le panier à la connexion et à l'inscription ----

    // Panier de visiteur n° 12, avec les lignes données
    private Panier panierVisiteur12(LignePanier... lignes) {
        Panier panier = new Panier(null);
        ReflectionTestUtils.setField(panier, "id", 12L);
        for (LignePanier ligne : lignes) {
            ReflectionTestUtils.setField(ligne, "panier", panier);
            panier.getLignes().add(ligne);
        }
        when(panierRepository.findById(12L)).thenReturn(Optional.of(panier));
        return panier;
    }

    @Test
    void sansPanierDeVisiteurRienNeChange() {
        panierService.rattacher(null, 7L);

        verify(panierRepository, never()).save(any());
        verify(panierRepository, never()).delete(any());
    }

    @Test
    void leMembreSansPanierRecupereCeluiDuVisiteur() {
        Panier visiteur = panierVisiteur12(new LignePanier(null, produit(3L, "21.99"), 2));
        when(panierRepository.findByUtilisateurId(7L)).thenReturn(Optional.empty());

        panierService.rattacher(12L, 7L);

        assertThat(visiteur.getUtilisateurId()).isEqualTo(7L);
        verify(panierRepository).save(visiteur);
        verify(panierRepository, never()).delete(any());
    }

    @Test
    void lesDeuxPaniersSontFusionnes() {
        Produit bleu = produit(3L, "21.99");
        Produit blanc = produit(1L, "19.99");
        Panier visiteur = panierVisiteur12(
                new LignePanier(null, bleu, 2), new LignePanier(null, blanc, 1));
        Panier membre = new Panier(7L);
        membre.getLignes().add(new LignePanier(membre, bleu, 1));
        when(panierRepository.findByUtilisateurId(7L)).thenReturn(Optional.of(membre));

        panierService.rattacher(12L, 7L);

        // Bleu : 1 + 2. Blanc : ajouté.
        assertThat(membre.getLignes()).hasSize(2);
        assertThat(membre.ligneDuProduit(3L)).get()
                .extracting(LignePanier::getQuantite).isEqualTo(3);
        assertThat(membre.ligneDuProduit(1L)).get()
                .extracting(LignePanier::getQuantite).isEqualTo(1);
        verify(panierRepository).save(membre);
        verify(panierRepository).delete(visiteur);
    }

    @Test
    void laFusionNeDepassePas99() {
        Produit bleu = produit(3L, "21.99");
        panierVisiteur12(new LignePanier(null, bleu, 60));
        Panier membre = new Panier(7L);
        membre.getLignes().add(new LignePanier(membre, bleu, 50));
        when(panierRepository.findByUtilisateurId(7L)).thenReturn(Optional.of(membre));

        panierService.rattacher(12L, 7L);

        assertThat(membre.getLignes().get(0).getQuantite()).isEqualTo(LignePanier.QUANTITE_MAX);
    }

    // Un id de session qui désigne déjà le panier d'un compte n'est pas un
    // panier de visiteur : on n'y touche pas.
    @Test
    void neTouchePasAuPanierDUnAutreMembre() {
        Panier autre = new Panier(9L);
        when(panierRepository.findById(12L)).thenReturn(Optional.of(autre));

        panierService.rattacher(12L, 7L);

        assertThat(autre.getUtilisateurId()).isEqualTo(9L);
        verify(panierRepository, never()).save(any());
        verify(panierRepository, never()).delete(any());
    }
}
