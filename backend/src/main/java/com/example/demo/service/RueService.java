package com.example.demo.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.text.Normalizer;
import java.time.Duration;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

// Suggestions de rues pendant la saisie de l'adresse.
//
// On interroge Photon (photon.komoot.io), un moteur de recherche gratuit
// basé sur OpenStreetMap et fait pour l'autocomplétion. Seuls le début du
// nom de rue et le code postal partent chez Photon : jamais le numéro de
// maison, ni le nom ou l'email du client.
//
// Deux usages :
// - suggestions() pendant la frappe ;
// - existe() pour refuser une rue inventée (voir AdresseService).
// Si Photon est lent ou en panne :
// - les suggestions lèvent RechercheRueIndisponibleException, et le
//   formulaire s'en passe ;
// - existe() demande à Nominatim, l'autre service de recherche
//   d'OpenStreetMap. Ses règles d'usage interdisent l'autocomplétion et
//   demandent au plus 1 requête par seconde : il ne sert donc qu'à cette
//   vérification, une fois par champ quitté ou formulaire envoyé, avec un
//   cache des réponses. Si lui aussi est en panne, existe() lève
//   RechercheRueIndisponibleException et la rue n'est pas refusée (on ne
//   bloque personne à cause d'une panne).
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

    // Règles d'usage de Nominatim : 1 requête par seconde au plus
    static final Duration INTERVALLE_NOMINATIM = Duration.ofSeconds(1);
    // Réponses de existe() gardées en mémoire, pour ne pas redemander la
    // même rue ; au-delà, on vide tout (simple, et largement suffisant ici)
    static final int CACHE_MAX = 2000;

    // Les règles d'usage de Photon et de Nominatim demandent un User-Agent
    // qui identifie l'application.
    private static final String USER_AGENT = "TshirtShop-FACE/1.0 (projet scolaire)";

    private final RestClient client;
    private final RestClient nominatim;
    private final long intervalleNominatim;
    private long dernierAppelNominatim;
    private final Map<String, Boolean> reponses = new ConcurrentHashMap<>();

    @Autowired
    public RueService(@Value("${photon.url:https://photon.komoot.io}") String urlPhoton,
                      @Value("${nominatim.url:https://nominatim.openstreetmap.org}") String urlNominatim) {
        this(RestClient.builder().baseUrl(urlPhoton).requestFactory(fabriqueAvecDelai(DELAI_PHOTON)),
                RestClient.builder().baseUrl(urlNominatim).requestFactory(fabriqueAvecDelai(DELAI_NOMINATIM)),
                INTERVALLE_NOMINATIM);
    }

    // Pour les tests : on y branche de faux serveurs Photon et Nominatim
    RueService(RestClient.Builder photon, RestClient.Builder nominatim, Duration intervalleNominatim) {
        this.client = photon.defaultHeader("User-Agent", USER_AGENT).build();
        this.nominatim = nominatim.defaultHeader("User-Agent", USER_AGENT).build();
        this.intervalleNominatim = intervalleNominatim.toNanos();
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

        ReponsePhoton reponse = rechercher(recherche, "fr");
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

    // La rue tapée existe-t-elle dans ce code postal ?
    //
    // On compare des noms « normalisés » (voir cle) : la casse, les accents,
    // les tirets et les abréviations courantes (av., bd, st…) ne comptent
    // pas. On demande les noms dans la langue locale : à Bruxelles, Photon
    // renvoie alors « Rue Neuve - Nieuwstraat », et les deux langues sont
    // acceptées.
    // Lève RechercheRueIndisponibleException si Photon ne répond pas.
    public boolean existe(String adresse, String codePostal) {
        String rue = nettoyer(adresse);
        String code = codePostal == null ? "" : codePostal.trim();
        if (rue.length() < LETTRES_MIN || rue.length() > LONGUEUR_MAX || !code.matches("\\d{4}")) {
            return false;
        }
        String cherchee = cle(rue);
        String cleCache = cherchee + "|" + code;
        Boolean connue = reponses.get(cleCache);
        if (connue != null) {
            return connue;
        }
        boolean existe;
        try {
            existe = existeSelonPhoton(rue, code, cherchee);
        } catch (RechercheRueIndisponibleException photonEnPanne) {
            existe = existeSelonNominatim(rue, code, cherchee);
        }
        if (reponses.size() >= CACHE_MAX) {
            reponses.clear();
        }
        reponses.put(cleCache, existe);
        return existe;
    }

    private boolean existeSelonPhoton(String rue, String code, String cherchee) {
        ReponsePhoton reponse = rechercher(rue + " " + code, "default");
        if (reponse == null || reponse.features() == null) {
            return false;
        }
        for (Lieu lieu : reponse.features()) {
            Proprietes p = lieu.properties();
            if (p != null && code.equals(p.postcode()) && memeRue(p.name(), cherchee)) {
                return true;
            }
        }
        return false;
    }

    // Recherche « structurée » de Nominatim : la rue et le code postal à
    // part. Elle renvoie les tronçons de cette rue dans ce code postal, ou
    // rien. Nominatim donne aussi « Rue Neuve - Nieuwstraat » à Bruxelles.
    private boolean existeSelonNominatim(String rue, String code, String cherchee) {
        LieuNominatim[] lieux;
        try {
            patienterPourNominatim();
            lieux = nominatim.get()
                    .uri(uri -> uri.path("/search")
                            .queryParam("street", rue)
                            .queryParam("postalcode", code)
                            .queryParam("countrycodes", "be")
                            .queryParam("format", "jsonv2")
                            .queryParam("addressdetails", 1)
                            .queryParam("limit", 10)
                            .build())
                    .retrieve()
                    .body(LieuNominatim[].class);
        } catch (RestClientException e) {
            throw new RechercheRueIndisponibleException(e);
        }
        if (lieux == null) {
            return false;
        }
        for (LieuNominatim lieu : lieux) {
            AdresseNominatim a = lieu.address();
            if (a == null) {
                continue;
            }
            boolean bonCode = a.postcode() == null || code.equals(a.postcode());
            if (bonCode && (memeRue(a.road(), cherchee) || memeRue(lieu.name(), cherchee))) {
                return true;
            }
        }
        return false;
    }

    // Au plus 1 appel par seconde à Nominatim (règles d'usage) : on attend
    // le temps qu'il faut. Une attente d'1 s au pire, rare en pratique.
    private synchronized void patienterPourNominatim() {
        long attente = dernierAppelNominatim + intervalleNominatim - System.nanoTime();
        if (dernierAppelNominatim != 0 && attente > 0) {
            try {
                Thread.sleep(Duration.ofNanos(attente));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        dernierAppelNominatim = System.nanoTime();
    }

    private static boolean memeRue(String nom, String cherchee) {
        if (nom == null) {
            return false;
        }
        for (String variante : variantes(nom)) {
            if (cle(variante).equals(cherchee)) {
                return true;
            }
        }
        return false;
    }

    private ReponsePhoton rechercher(String recherche, String langue) {
        try {
            return client.get()
                    .uri(uri -> uri.path("/api/")
                            .queryParam("q", recherche)
                            .queryParam("layer", "street")
                            .queryParam("countrycode", "BE")
                            .queryParam("lang", langue)
                            .queryParam("limit", RESULTATS_DEMANDES)
                            .build())
                    .retrieve()
                    .body(ReponsePhoton.class);
        } catch (RestClientException e) {
            throw new RechercheRueIndisponibleException(e);
        }
    }

    // « Rue Neuve - Nieuwstraat » -> le nom complet et chaque langue. Le
    // tiret entouré d'espaces sépare les langues ; celui de « Saint-Gilles »
    // n'en a pas.
    static List<String> variantes(String nom) {
        List<String> noms = new java.util.ArrayList<>();
        noms.add(nom);
        noms.addAll(Arrays.asList(nom.split("\\s+-\\s+")));
        return noms;
    }

    // Abréviations courantes des adresses belges -> mot complet
    private static final Map<String, String> ABREVIATIONS = Map.ofEntries(
            Map.entry("av", "avenue"), Map.entry("ave", "avenue"),
            Map.entry("bd", "boulevard"), Map.entry("bld", "boulevard"),
            Map.entry("blvd", "boulevard"), Map.entry("boul", "boulevard"),
            Map.entry("ch", "chaussee"), Map.entry("chee", "chaussee"),
            Map.entry("pl", "place"), Map.entry("sq", "square"),
            Map.entry("st", "saint"), Map.entry("ste", "sainte"));

    // Mots de la boîte aux lettres (« 12 bte 3 ») : pas dans le nom de rue
    private static final Set<String> BOITE = Set.of("bte", "boite", "bus", "bt");

    // Forme comparable d'un nom de rue : « Av. Saint-Gilles » et
    // « avenue st gilles » donnent tous deux « avenue saint gilles ». Les
    // chiffres sont retirés des deux côtés (« Rue du 11 Novembre »), comme
    // le numéro de maison dans ce que le client a tapé.
    static String cle(String nom) {
        String sansAccents = Normalizer.normalize(nettoyer(nom), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return Arrays.stream(sansAccents.toLowerCase(Locale.ROOT).split("[^a-z]+"))
                .filter(mot -> !mot.isEmpty() && !BOITE.contains(mot))
                .map(mot -> ABREVIATIONS.getOrDefault(mot, mot))
                .collect(Collectors.joining(" "));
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

    // Photon répond pendant la frappe : il ne doit pas faire attendre
    static final Duration DELAI_PHOTON = Duration.ofSeconds(3);
    // Nominatim ne sert qu'au champ quitté ou au formulaire envoyé, et met
    // parfois plus de 3 s à dire qu'une rue n'existe pas
    static final Duration DELAI_NOMINATIM = Duration.ofSeconds(6);

    private static SimpleClientHttpRequestFactory fabriqueAvecDelai(Duration lecture) {
        SimpleClientHttpRequestFactory fabrique = new SimpleClientHttpRequestFactory();
        fabrique.setConnectTimeout(Duration.ofSeconds(2));
        fabrique.setReadTimeout(lecture);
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

    // Ce qu'on lit d'une réponse de Nominatim (format jsonv2)
    @JsonIgnoreProperties(ignoreUnknown = true)
    record LieuNominatim(String name, AdresseNominatim address) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AdresseNominatim(String road, String postcode) {}
}
