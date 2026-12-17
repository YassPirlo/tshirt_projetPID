package com.example.demo.service;

import com.example.demo.dto.AdresseLivraison;
import com.example.demo.dto.CommandeRequete;
import com.example.demo.model.Commande;
import com.example.demo.model.LignePanier;
import com.example.demo.model.Panier;
import com.example.demo.model.Produit;
import com.example.demo.model.StatutCommande;
import com.example.demo.model.Transporteur;
import com.example.demo.repository.CommandeRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Étape 6 (US11) : créer une commande à partir du panier.
@ExtendWith(MockitoExtension.class)
// LENIENT : le panier est préparé dans @BeforeEach, mais certains tests
// échouent avant de le lire (transporteur inconnu…)
@MockitoSettings(strictness = Strictness.LENIENT)
class CommandeServiceTest {

    @Mock
    private CommandeRepository commandeRepository;

    @Mock
    private PanierService panierService;

    @Mock
    private AdresseService adresseService;

    @InjectMocks
    private CommandeService commandeService;

    private Panier panier;

    private static final AdresseLivraison ADRESSE = new AdresseLivraison(
            "Léa", "Martin", "lea@face.be", "Rue Haute 12", "4000", "Liège", "BE");

    private static Produit produit(Long id, String nom, String prix) {
        Produit produit = new Produit();
        ReflectionTestUtils.setField(produit, "id", id);
        produit.setNom(nom);
        ReflectionTestUtils.setField(produit, "prix", new BigDecimal(prix));
        return produit;
    }

    // Panier du membre 7 : 2 t-shirts bleus (21,99) et 1 blanc (19,99)
    @BeforeEach
    void panierDuMembre7() {
        panier = new Panier(7L);
        panier.getLignes().add(new LignePanier(panier, produit(3L, "T-shirt bleu", "21.99"), 2));
        panier.getLignes().add(new LignePanier(panier, produit(1L, "T-shirt blanc", "19.99"), 1));
        when(panierService.trouver(7L, null)).thenReturn(Optional.of(panier));
        when(commandeRepository.save(any(Commande.class))).thenAnswer(appel -> appel.getArgument(0));
    }

    private Commande creer(String transporteur) {
        return commandeService.creer(7L, new CommandeRequete(ADRESSE, transporteur));
    }

    @Test
    void creeUneCommandeEnAttenteDePaiementAvecLesMontantsDuServeur() {
        Commande commande = creer("BPOST_DOMICILE");

        assertThat(commande.getStatut()).isEqualTo(StatutCommande.EN_ATTENTE_PAIEMENT);
        assertThat(commande.getUtilisateurId()).isEqualTo(7L);
        assertThat(commande.getLignes()).hasSize(2);
        // 2 × 21,99 + 19,99
        assertThat(commande.getSousTotal()).isEqualByComparingTo("63.97");
        assertThat(commande.getFraisPort()).isEqualByComparingTo("4.95");
        assertThat(commande.getTotal()).isEqualByComparingTo("68.92");
        assertThat(commande.getVille()).isEqualTo("Liège");
        verify(adresseService).verifier("BE", "4000", "Liège");
        verify(adresseService).verifierRue("Rue Haute 12", "4000");
    }

    @Test
    void lesFraisDependentDuTransporteur() {
        assertThat(creer("POINT_RELAIS").getTotal()).isEqualByComparingTo("67.47");
        assertThat(creer("RETRAIT").getTotal()).isEqualByComparingTo("63.97");
        assertThat(creer("RETRAIT").getTransporteur()).isEqualTo(Transporteur.RETRAIT);
    }

    // Le nom et le prix sont copiés : changer le produit ensuite ne
    // modifie pas la commande
    @Test
    void copieLeNomEtLePrixDuProduit() {
        Commande commande = creer("RETRAIT");
        Produit bleu = panier.getLignes().get(0).getProduit();

        bleu.setNom("Autre nom");
        ReflectionTestUtils.setField(bleu, "prix", new BigDecimal("99.00"));

        assertThat(commande.getLignes().get(0).getNom()).isEqualTo("T-shirt bleu");
        assertThat(commande.getLignes().get(0).getPrixUnitaire()).isEqualByComparingTo("21.99");
        assertThat(commande.getLignes().get(0).getProduitId()).isEqualTo(3L);
    }

    @Test
    void neVidePasLePanier() {
        creer("RETRAIT");

        assertThat(panier.getLignes()).hasSize(2);
    }

    @Test
    void refuseUnPanierVide() {
        panier.getLignes().clear();

        assertThatThrownBy(() -> creer("RETRAIT")).isInstanceOf(PanierVideException.class);
        verify(commandeRepository, never()).save(any());
    }

    @Test
    void refuseSansPanier() {
        when(panierService.trouver(8L, null)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> commandeService.creer(8L,
                new CommandeRequete(ADRESSE, "RETRAIT")))
                .isInstanceOf(PanierVideException.class);
    }

    // Seuls les membres commandent : le controller répond déjà 401, le
    // service refuse aussi, sans lire de panier ni rien enregistrer
    @Test
    void refuseUnVisiteur() {
        assertThatThrownBy(() -> commandeService.creer(null,
                new CommandeRequete(ADRESSE, "RETRAIT")))
                .isInstanceOf(NonConnecteException.class);
        verify(panierService, never()).trouver(any(), any());
        verify(commandeRepository, never()).save(any());
    }

    @Test
    void refuseUnTransporteurInconnu() {
        assertThatThrownBy(() -> creer("DRONE")).isInstanceOf(TransporteurInconnuException.class);
        verify(commandeRepository, never()).save(any());
    }

    @Test
    void refuseUneAdresseQuiNExistePas() {
        doThrow(new AdresseInvalideException("Ce code postal n'existe pas en Belgique"))
                .when(adresseService).verifier("BE", "4000", "Liège");

        assertThatThrownBy(() -> creer("RETRAIT")).isInstanceOf(AdresseInvalideException.class);
        verify(commandeRepository, never()).save(any());
    }

    // ---- Étape 7 : qui a le droit de voir une commande ----

    // Commande n° 41, passée par le membre donné (null = ancienne commande
    // sans compte, d'avant la connexion obligatoire)
    private Commande commande41(Long utilisateurId) {
        Commande commande = new Commande(utilisateurId, "Léa", "Martin", "lea@face.be",
                "Rue Haute 12", "4000", "Liège", "BE", Transporteur.RETRAIT);
        ReflectionTestUtils.setField(commande, "id", 41L);
        when(commandeRepository.findById(41L)).thenReturn(Optional.of(commande));
        return commande;
    }

    @Test
    void leMembreVoitSaCommande() {
        Commande sienne = commande41(7L);

        assertThat(commandeService.trouverAccessible(41L, 7L)).contains(sienne);
    }

    @Test
    void unAutreMembreNeLaVoitPas() {
        commande41(7L);

        assertThat(commandeService.trouverAccessible(41L, 8L)).isEmpty();
    }

    @Test
    void unVisiteurNeVoitAucuneCommande() {
        commande41(7L);

        assertThat(commandeService.trouverAccessible(41L, null)).isEmpty();
        verify(commandeRepository, never()).findById(any());
    }

    // Les anciennes commandes sans compte ne sont plus accessibles à personne
    @Test
    void uneCommandeSansCompteNEstAccessibleAPersonne() {
        commande41(null);

        assertThat(commandeService.trouverAccessible(41L, 7L)).isEmpty();
        assertThat(commandeService.trouverAccessible(41L, null)).isEmpty();
    }

    @Test
    void uneCommandeInexistanteNEstPasTrouvee() {
        when(commandeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThat(commandeService.trouverAccessible(99L, 7L)).isEmpty();
    }
}
