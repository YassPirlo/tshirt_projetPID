package com.example.demo.service;

import com.example.demo.model.Panier;
import com.example.demo.repository.PanierRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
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
}
