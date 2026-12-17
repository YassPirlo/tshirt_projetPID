package com.example.demo.service;

import com.example.demo.model.Localite;
import com.example.demo.repository.LocaliteRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

// Vérifie qu'une adresse existe réellement : le code postal doit être un
// vrai code belge, et la ville doit être une localité de ce code.
// Utilisé à l'inscription (US5) et à la modification du profil (US6).
//
// Le code postal et la ville se vérifient avec la table localite (liste
// officielle bpost). La rue se vérifie avec OpenStreetMap (RueService) :
// une rue inventée est refusée, mais si Photon ne répond pas, on laisse
// passer plutôt que de bloquer tout le monde.
@Service
public class AdresseService {

    // Seule la Belgique est disponible pour l'instant. Pour ajouter un pays,
    // il faudra sa liste de codes postaux et l'ajouter ici.
    public static final String BELGIQUE = "BE";

    static final String PAYS_NON_PRIS_EN_CHARGE =
            "Seule la Belgique est disponible pour l'instant";
    static final String CODE_POSTAL_INCONNU =
            "Ce code postal n'existe pas en Belgique";
    static final String VILLE_INCORRECTE =
            "La ville ne correspond pas à ce code postal";
    static final String RUE_INTROUVABLE =
            "Cette rue n'existe pas dans ce code postal. Choisissez-la dans les suggestions.";

    private static final Logger journal = LoggerFactory.getLogger(AdresseService.class);

    private final LocaliteRepository localiteRepository;
    private final RueService rueService;
    // false dans les tests d'intégration : ils n'appellent pas Photon
    private final boolean verifierRues;

    public AdresseService(LocaliteRepository localiteRepository, RueService rueService,
                          @Value("${adresse.verifier-rue:true}") boolean verifierRues) {
        this.localiteRepository = localiteRepository;
        this.rueService = rueService;
        this.verifierRues = verifierRues;
    }

    // Noms des localités d'un code postal, par ordre alphabétique.
    // Liste vide si le code n'existe pas ou n'a pas 4 chiffres : on ne
    // fait même pas la requête dans ce cas.
    public List<String> localites(String codePostal) {
        if (codePostal == null || !codePostal.trim().matches("\\d{4}")) {
            return List.of();
        }
        return localiteRepository.findByCodePostalOrderByNomAsc(codePostal.trim()).stream()
                .map(Localite::getNom)
                .toList();
    }

    // Lève AdresseInvalideException si le pays, le code postal ou la ville
    // ne vont pas. Le message dit lequel, pour que le client corrige.
    public void verifier(String pays, String codePostal, String ville) {
        if (!BELGIQUE.equals(pays)) {
            throw new AdresseInvalideException(PAYS_NON_PRIS_EN_CHARGE);
        }
        if (localites(codePostal).isEmpty()) {
            throw new AdresseInvalideException(CODE_POSTAL_INCONNU);
        }
        if (!localiteRepository.existsByCodePostalAndNom(codePostal.trim(), ville.trim())) {
            throw new AdresseInvalideException(VILLE_INCORRECTE);
        }
    }

    // Lève AdresseInvalideException si la rue n'existe pas dans ce code
    // postal. À appeler après verifier() : le code postal est alors valide.
    public void verifierRue(String adresse, String codePostal) {
        if (!verifierRues) {
            return;
        }
        boolean existe;
        try {
            existe = rueService.existe(adresse, codePostal);
        } catch (RechercheRueIndisponibleException e) {
            journal.warn("Photon indisponible, rue non vérifiée : {}", e.getMessage());
            return;
        }
        if (!existe) {
            throw new AdresseInvalideException(RUE_INTROUVABLE);
        }
    }
}
