package com.example.demo.service;

import com.example.demo.model.Commande;
import com.example.demo.model.MoyenPaiement;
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
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

// Étape 9 (US10) : démarrer le paiement d'une commande. Stripe est
// remplacé par un faux (PasserelleStripe simulée) : aucun appel réseau.
@ExtendWith(MockitoExtension.class)
// LENIENT : la commande est préparée dans @BeforeEach, certains tests
// échouent avant de l'enregistrer
@MockitoSettings(strictness = Strictness.LENIENT)
class PaiementServiceTest {

    @Mock
    private CommandeService commandeService;

    @Mock
    private CommandeRepository commandeRepository;

    @Mock
    private PanierService panierService;

    @Mock
    private PasserelleStripe passerelleStripe;

    @InjectMocks
    private PaiementService paiementService;

    private Commande commande;

    // Commande n° 41 du membre 7, 48,93 € en attente de paiement
    @BeforeEach
    void commandeDuMembre7() {
        commande = new Commande(7L, "Léa", "Martin", "lea@face.be", "Rue Haute 12",
                "4000", "Liège", "BE", Transporteur.BPOST_DOMICILE);
        ReflectionTestUtils.setField(commande, "id", 41L);
        ReflectionTestUtils.setField(commande, "total", new BigDecimal("48.93"));
        when(commandeService.trouverAccessible(41L, 7L, Set.of())).thenReturn(Optional.of(commande));
        when(commandeRepository.save(any(Commande.class))).thenAnswer(appel -> appel.getArgument(0));
        when(passerelleStripe.creerPaiement(anyLong(), any(), any()))
                .thenReturn(new IntentionPaiement("pi_123", "pi_123_secret_abc"));
    }

    private PaiementService.Resultat payer(String moyen) {
        return paiementService.payer(41L, moyen, 7L, Set.of(), null);
    }

    @Test
    void parCarteCreeLePaiementStripeDuTotalEnCentimes() {
        PaiementService.Resultat resultat = payer("CARTE_CREDIT");

        verify(passerelleStripe).creerPaiement(4893L, MoyenPaiement.CARTE_CREDIT, 41L);
        assertThat(resultat.clientSecret()).isEqualTo("pi_123_secret_abc");
        assertThat(commande.getReferencePaiement()).isEqualTo("pi_123");
        assertThat(commande.getMoyenPaiement()).isEqualTo("CARTE_CREDIT");
    }

    // La commande ne passe PAYEE qu'après vérification chez Stripe
    // (étape 11) : pas avant, et le panier n'est pas encore vidé
    @Test
    void parStripeLaCommandeResteEnAttenteEtLePanierRempli() {
        payer("BANCONTACT");

        verify(passerelleStripe).creerPaiement(4893L, MoyenPaiement.BANCONTACT, 41L);
        assertThat(commande.getStatut()).isEqualTo(StatutCommande.EN_ATTENTE_PAIEMENT);
        verify(panierService, never()).vider(any(), any());
    }

    @Test
    void unMoyenSimulePayeTouteSuiteEtVideLePanier() {
        PaiementService.Resultat resultat = payer("PAYPAL");

        assertThat(resultat.clientSecret()).isNull();
        assertThat(commande.getStatut()).isEqualTo(StatutCommande.PAYEE);
        assertThat(commande.getMoyenPaiement()).isEqualTo("PAYPAL");
        verify(panierService).vider(7L, null);
        verify(commandeRepository).save(commande);
        verifyNoInteractions(passerelleStripe);
    }

    // Le paiement par carte avait été commencé, puis la personne choisit le
    // virement : l'ancienne référence Stripe ne doit pas rester
    @Test
    void unMoyenSimuleEffaceUneReferenceStripePrecedente() {
        commande.setReferencePaiement("pi_ancien");

        payer("VIREMENT");

        assertThat(commande.getReferencePaiement()).isNull();
    }

    @Test
    void uneCommandeInaccessibleEstIntrouvable() {
        assertThatThrownBy(() -> paiementService.payer(41L, "PAYPAL", 8L, Set.of(), null))
                .isInstanceOf(CommandeIntrouvableException.class);
        verifyNoInteractions(passerelleStripe, panierService);
    }

    @Test
    void unMoyenInconnuEstRefuse() {
        assertThatThrownBy(() -> payer("BITCOIN"))
                .isInstanceOf(MoyenPaiementInconnuException.class);
        verifyNoInteractions(passerelleStripe);
        assertThat(commande.getMoyenPaiement()).isNull();
    }

    // Empêche de payer deux fois la même commande
    @Test
    void uneCommandeDejaPayeeNePeutPasEtreRepayee() {
        commande.setStatut(StatutCommande.PAYEE);

        assertThatThrownBy(() -> payer("CARTE_CREDIT"))
                .isInstanceOf(CommandeNonPayableException.class);
        assertThatThrownBy(() -> payer("PAYPAL"))
                .isInstanceOf(CommandeNonPayableException.class);
        verifyNoInteractions(passerelleStripe, panierService);
    }

    @Test
    void stripeIndisponibleNeModifiePasLaCommande() {
        when(passerelleStripe.creerPaiement(anyLong(), any(), any()))
                .thenThrow(new PaiementIndisponibleException());

        assertThatThrownBy(() -> payer("CARTE_DEBIT"))
                .isInstanceOf(PaiementIndisponibleException.class);
        assertThat(commande.getStatut()).isEqualTo(StatutCommande.EN_ATTENTE_PAIEMENT);
        assertThat(commande.getReferencePaiement()).isNull();
        verify(commandeRepository, never()).save(any());
    }

    @Test
    void convertitLesMontantsEnCentimes() {
        assertThat(PaiementService.enCentimes(new BigDecimal("48.93"))).isEqualTo(4893L);
        assertThat(PaiementService.enCentimes(new BigDecimal("20.00"))).isEqualTo(2000L);
        assertThat(PaiementService.enCentimes(new BigDecimal("0.50"))).isEqualTo(50L);
    }

    // ---- Étape 11 : confirmer un paiement par carte ou Bancontact ----

    private static EtatPaiement etat(String statut, long centimes, String devise, String commande) {
        return new EtatPaiement(statut, centimes, devise, commande);
    }

    private Commande confirmer() {
        return paiementService.confirmer(41L, 7L, Set.of(), null);
    }

    @Test
    void unPaiementReussiPasseLaCommandePayeeEtVideLePanier() {
        commande.setReferencePaiement("pi_123");
        when(passerelleStripe.lirePaiement("pi_123")).thenReturn(etat("succeeded", 4893, "eur", "41"));

        assertThat(confirmer().getStatut()).isEqualTo(StatutCommande.PAYEE);
        verify(panierService).vider(7L, null);
        verify(commandeRepository).save(commande);
    }

    // Refusé, abandonné, authentification pas finie… : rien ne change
    @Test
    void unPaiementNonAboutiNeChangeRien() {
        commande.setReferencePaiement("pi_123");
        for (String statut : new String[] {"requires_payment_method", "requires_action", "processing", "canceled"}) {
            when(passerelleStripe.lirePaiement("pi_123")).thenReturn(etat(statut, 0, "eur", "41"));

            assertThatThrownBy(this::confirmer).isInstanceOf(PaiementNonAboutiException.class);
        }
        assertThat(commande.getStatut()).isEqualTo(StatutCommande.EN_ATTENTE_PAIEMENT);
        verify(panierService, never()).vider(any(), any());
        verify(commandeRepository, never()).save(any());
    }

    // Le montant encaissé doit être le total de la commande, en euros, et
    // le paiement doit avoir été créé pour CETTE commande
    @Test
    void unPaiementQuiNeCorrespondPasALaCommandeEstRefuse() {
        commande.setReferencePaiement("pi_123");
        for (EtatPaiement faux : new EtatPaiement[] {
                etat("succeeded", 100, "eur", "41"),
                etat("succeeded", 4893, "usd", "41"),
                etat("succeeded", 4893, "eur", "42"),
                etat("succeeded", 4893, "eur", null)}) {
            when(passerelleStripe.lirePaiement("pi_123")).thenReturn(faux);

            assertThatThrownBy(this::confirmer).isInstanceOf(PaiementNonAboutiException.class);
        }
        assertThat(commande.getStatut()).isEqualTo(StatutCommande.EN_ATTENTE_PAIEMENT);
        verify(panierService, never()).vider(any(), any());
    }

    @Test
    void sansPaiementDemarreIlNyARienAConfirmer() {
        assertThatThrownBy(this::confirmer).isInstanceOf(PaiementNonAboutiException.class);
        verify(passerelleStripe, never()).lirePaiement(anyString());
    }

    // La page de retour rechargée : pas d'erreur, et Stripe n'est pas relu
    @Test
    void uneCommandeDejaPayeeEstRenvoyeeTelleQuelle() {
        commande.setStatut(StatutCommande.PAYEE);

        assertThat(confirmer()).isSameAs(commande);
        verifyNoInteractions(passerelleStripe, panierService);
    }

    @Test
    void uneCommandeAnnuleeNePeutPasEtreConfirmee() {
        commande.setStatut(StatutCommande.ANNULEE);
        commande.setReferencePaiement("pi_123");

        assertThatThrownBy(this::confirmer).isInstanceOf(CommandeNonPayableException.class);
        verifyNoInteractions(passerelleStripe);
    }

    @Test
    void uneCommandeInaccessibleNePeutPasEtreConfirmee() {
        assertThatThrownBy(() -> paiementService.confirmer(41L, 8L, Set.of(), null))
                .isInstanceOf(CommandeIntrouvableException.class);
        verifyNoInteractions(passerelleStripe, panierService);
    }
}
