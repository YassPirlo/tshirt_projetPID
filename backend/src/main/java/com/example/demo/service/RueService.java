package com.example.demo.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

// Suggestions de rues pendant la saisie de l'adresse.
//
// On interroge Photon (photon.komoot.io), un moteur de recherche gratuit
// basé sur OpenStreetMap et fait pour l'autocomplétion. Seuls le début du
// nom de rue et le code postal partent chez Photon : jamais le numéro de
// maison, ni le nom ou l'email du client.
//
// Ce n'est qu'une aide : une rue absente d'OpenStreetMap (toute neuve,
// mal orthographiée dans les données) ne bloque pas la commande. Si
// Photon est lent ou en panne, on lève RechercheRueIndisponibleException
// et le formulaire s'en passe.
@Service
public class RueService {

    // Au-delà, la liste de suggestions devient illisible
    static final int SUGGESTIONS_MAX = 8;
    // Photon renvoie aussi des rues d'autres codes : on en demande plus
    // pour en garder assez après le filtre sur le code postal.
    static final int RESULTATS_DEMANDES = 20;
    // En dessous, trop de rues correspondent : on n'appelle pas Photon
    static final int LETTRES_MIN = 3;
    // Au-delà, ce n'est plus un nom de rue : on n'appelle pas Photon
    static final int LONGUEUR_MAX = 100;

    private final RestClient client;

    @Autowired
    public RueService(@Value("${photon.url:https://photon.komoot.io}") String urlPhoton) {
        this(RestClient.builder().baseUrl(urlPhoton).requestFactory(fabriqueAvecDelai()));
    }

    // Pour les tests : on y branche un faux serveur Photon
    RueService(RestClient.Builder builder) {
        // Les règles d'usage de Photon demandent un User-Agent qui
        // identifie l'application.
        this.client = builder.defaultHeader("User-Agent", "TshirtShop-FACE/1.0 (projet scolaire)").build();
    }

    // Rues de Belgique dont le nom commence par ce qui est tapé. Avec un
    // code postal à 4 chiffres, seules les rues de ce code sont gardées.
    // Chaque rue n'apparaît qu'une fois, dans l'ordre de pertinence donné
    // par Photon.
    public List<Rue> suggestions(String saisie, String codePostal) {
        String debut = nettoyer(saisie);
        if (debut.length() < LETTRES_MIN || debut.length() > LONGUEUR_MAX) {
            return List.of();
        }
        String code = codePostal == null ? "" : codePostal.trim();
        boolean codeComplet = code.matches("\\d{4}");
        // Le code postal dans la recherche aide Photon à classer les rues
        // de ce code en premier.
        String recherche = codeComplet ? debut + " " + code : debut;

        ReponsePhoton reponse;
        try {
            reponse = client.get()
                    .uri(uri -> uri.path("/api/")
                            .queryParam("q", recherche)
                            .queryParam("layer", "street")
                            .queryParam("countrycode", "BE")
                            .queryParam("lang", "fr")
                            .queryParam("limit", RESULTATS_DEMANDES)
                            .build())
                    .retrieve()
                    .body(ReponsePhoton.class);
        } catch (RestClientException e) {
            throw new RechercheRueIndisponibleException(e);
        }
        if (reponse == null || reponse.features() == null) {
            return List.of();
        }

        Set<Rue> rues = new LinkedHashSet<>();
        for (Lieu lieu : reponse.features()) {
            Proprietes p = lieu.properties();
            if (p == null || p.name() == null || p.name().isBlank() || p.postcode() == null) {
                continue;
            }
            if (codeComplet && !code.equals(p.postcode())) {
                continue;
            }
            rues.add(new Rue(p.name(), p.postcode(), Objects.requireNonNullElse(p.city(), "")));
            if (rues.size() == SUGGESTIONS_MAX) {
                break;
            }
        }
        return List.copyOf(rues);
    }

    // On retire les chiffres (le numéro de maison) et les espaces en trop :
    // seul le nom de la rue part chez Photon.
    static String nettoyer(String saisie) {
        if (saisie == null) {
            return "";
        }
        return saisie.replaceAll("[0-9]+[a-zA-Z]?\\b", " ")
                .replaceAll("[,/]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    // Photon ne doit pas faire attendre le formulaire
    private static SimpleClientHttpRequestFactory fabriqueAvecDelai() {
        SimpleClientHttpRequestFactory fabrique = new SimpleClientHttpRequestFactory();
        fabrique.setConnectTimeout(Duration.ofSeconds(2));
        fabrique.setReadTimeout(Duration.ofSeconds(3));
        return fabrique;
    }

    // Une suggestion : « Rue Saint-Gilles », 4000, Liège
    public record Rue(String nom, String codePostal, String ville) {}

    // Ce qu'on lit de la réponse de Photon (du GeoJSON) ; le reste est ignoré
    @JsonIgnoreProperties(ignoreUnknown = true)
    record ReponsePhoton(List<Lieu> features) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Lieu(Proprietes properties) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Proprietes(String name, String postcode, String city) {}
}
