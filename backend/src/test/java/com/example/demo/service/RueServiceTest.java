package com.example.demo.service;

import com.example.demo.service.RueService.Rue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.never;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.hamcrest.Matchers.startsWith;

// Photon est remplacé par un faux serveur : les tests ne sortent pas sur Internet.
// Les valeurs attendues dans l'URL sont encodées (%20 = espace).
class RueServiceTest {

    private MockRestServiceServer photon;
    private MockRestServiceServer nominatim;
    private RueService service;

    @BeforeEach
    void preparer() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://photon.test");
        photon = MockRestServiceServer.bindTo(builder).build();
        RestClient.Builder builderNominatim = RestClient.builder().baseUrl("http://nominatim.test");
        nominatim = MockRestServiceServer.bindTo(builderNominatim).build();
        // Sans attente entre deux appels à Nominatim : les tests restent rapides
        service = new RueService(builder, builderNominatim, java.time.Duration.ZERO);
    }

    private static String lieu(String nom, String codePostal, String ville) {
        return """
                {"type":"Feature","properties":{"name":"%s","postcode":"%s","city":"%s",
                 "countrycode":"BE","type":"street"},"geometry":{"type":"Point","coordinates":[5.5,50.6]}}"""
                .formatted(nom, codePostal, ville);
    }

    private static String reponse(String... lieux) {
        return "{\"type\":\"FeatureCollection\",\"features\":[" + String.join(",", lieux) + "]}";
    }

    @Test
    void gardeLesRuesDuCodePostalSansDoublon() {
        photon.expect(requestTo(startsWith("http://photon.test/api/")))
                .andExpect(queryParam("q", "saint%20gi%204000"))
                .andExpect(queryParam("countrycode", "BE"))
                .andExpect(queryParam("layer", "street"))
                .andExpect(header("User-Agent", startsWith("TshirtShop-FACE")))
                .andRespond(withSuccess(reponse(
                        lieu("Rue Saint-Gilles", "4000", "Liège"),
                        lieu("Rue Saint-Gilles", "4000", "Liège"),
                        lieu("Rue Saint-Gilles", "1060", "Saint-Gilles"),
                        lieu("Rue Saint-Gilles", "4000", "Liège")), MediaType.APPLICATION_JSON));

        List<Rue> rues = service.suggestions("saint gi", "4000");

        assertThat(rues).containsExactly(new Rue("Rue Saint-Gilles", "4000", "Liège"));
        photon.verify();
    }

    // Sans code postal complet, toute la Belgique
    @Test
    void sansCodePostalGardeToutesLesRues() {
        photon.expect(requestTo(startsWith("http://photon.test/api/")))
                .andExpect(queryParam("q", "saint%20gi"))
                .andRespond(withSuccess(reponse(
                        lieu("Rue Saint-Gilles", "4000", "Liège"),
                        lieu("Rue Saint-Gilles", "1060", "Saint-Gilles")), MediaType.APPLICATION_JSON));

        assertThat(service.suggestions("saint gi", "40")).extracting(Rue::codePostal)
                .containsExactly("4000", "1060");
    }

    // Le numéro de maison ne part jamais chez Photon
    @Test
    void nEnvoiePasLeNumeroDeMaison() {
        photon.expect(requestTo(startsWith("http://photon.test/api/")))
                .andExpect(queryParam("q", "Rue%20Saint-Gilles%204000"))
                .andRespond(withSuccess(reponse(), MediaType.APPLICATION_JSON));

        assertThat(service.suggestions("Rue Saint-Gilles 12b, ", "4000")).isEmpty();
        photon.verify();
    }

    @Test
    void nettoyerRetireNumerosEtEspaces() {
        assertThat(RueService.nettoyer("  Rue  du Pont 12 / 3 ")).isEqualTo("Rue du Pont");
        assertThat(RueService.nettoyer("Avenue Louise 54A")).isEqualTo("Avenue Louise");
        assertThat(RueService.nettoyer(null)).isEmpty();
    }

    // Moins de 3 lettres : trop vague, on n'appelle même pas Photon
    @Test
    void tropCourtNAppellePasPhoton() {
        photon.expect(never(), requestTo(startsWith("http://photon.test")));

        assertThat(service.suggestions("ru", "4000")).isEmpty();
        assertThat(service.suggestions("12 ", "4000")).isEmpty();
        // Plus de 100 caractères : ce n'est pas un nom de rue
        assertThat(service.suggestions("rue ".repeat(30), "4000")).isEmpty();
        photon.verify();
    }

    @Test
    void ignoreLesLieuxSansNomOuSansCode() {
        photon.expect(requestTo(startsWith("http://photon.test/api/")))
                .andRespond(withSuccess("""
                        {"features":[{"properties":{"postcode":"4000"}},
                                     {"properties":{"name":"Rue Sans Code"}},
                                     {"properties":{"name":"Rue Darchis","postcode":"4000"}}]}""",
                        MediaType.APPLICATION_JSON));

        assertThat(service.suggestions("rue", "4000"))
                .containsExactly(new Rue("Rue Darchis", "4000", ""));
    }

    @Test
    void limiteLeNombreDeSuggestions() {
        String[] lieux = new String[12];
        for (int i = 0; i < lieux.length; i++) {
            lieux[i] = lieu("Rue " + i, "4000", "Liège");
        }
        photon.expect(requestTo(startsWith("http://photon.test/api/")))
                .andRespond(withSuccess(reponse(lieux), MediaType.APPLICATION_JSON));

        assertThat(service.suggestions("rue", "4000")).hasSize(RueService.SUGGESTIONS_MAX);
    }

    @Test
    void photonEnPanneLeveUneExceptionDediee() {
        photon.expect(requestTo(startsWith("http://photon.test/api/")))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> service.suggestions("rue du pont", "4000"))
                .isInstanceOf(RechercheRueIndisponibleException.class);
    }

    // ---------- existe() : refuser une rue inventée ----------

    @Test
    void reconnaitUneRueMemeEcriteAutrement() {
        // Ce que Photon renvoie avec lang=default à Liège
        String liege = reponse(lieu("Rue Saint-Gilles", "4000", "Liège"));
        // Un seul appel : les trois écritures donnent la même rue, et la
        // réponse est gardée en mémoire
        photon.expect(requestTo(startsWith("http://photon.test/api/")))
                .andExpect(queryParam("lang", "default"))
                .andRespond(withSuccess(liege, MediaType.APPLICATION_JSON));

        assertThat(service.existe("Rue Saint-Gilles 12", "4000")).isTrue();
        assertThat(service.existe("rue saint gilles", "4000")).isTrue();
        assertThat(service.existe("RUE ST-GILLES 3 bte 2", "4000")).isTrue();
        photon.verify();
    }

    // Bruxelles : Photon renvoie « Rue Neuve - Nieuwstraat », les deux
    // langues sont acceptées
    @Test
    void accepteLesDeuxLanguesABruxelles() {
        String bruxelles = reponse(lieu("Rue Neuve - Nieuwstraat", "1000", "Bruxelles"));
        photon.expect(requestTo(startsWith("http://photon.test/api/")))
                .andRespond(withSuccess(bruxelles, MediaType.APPLICATION_JSON));
        photon.expect(requestTo(startsWith("http://photon.test/api/")))
                .andRespond(withSuccess(bruxelles, MediaType.APPLICATION_JSON));

        assertThat(service.existe("Nieuwstraat 5", "1000")).isTrue();
        assertThat(service.existe("rue neuve 5", "1000")).isTrue();
    }

    @Test
    void reconnaitLesAbreviations() {
        photon.expect(requestTo(startsWith("http://photon.test/api/")))
                .andRespond(withSuccess(reponse(lieu("Avenue Louise - Louizalaan", "1050", "Ixelles")),
                        MediaType.APPLICATION_JSON));

        assertThat(service.existe("av. Louise 54", "1050")).isTrue();
    }

    // Photon renvoie toujours des rues « proches » : il faut le même nom
    @Test
    void refuseUneRueInventee() {
        photon.expect(requestTo(startsWith("http://photon.test/api/")))
                .andExpect(queryParam("q", "rue%20mbayo%201070"))
                .andRespond(withSuccess(reponse(
                        lieu("Rue Van Soust - Van Souststraat", "1070", "Anderlecht"),
                        lieu("Rue de Dilbeek - Dilbeekse Straat", "1070", "Anderlecht")),
                        MediaType.APPLICATION_JSON));

        assertThat(service.existe("rue mbayo 123", "1070")).isFalse();
        photon.verify();
    }

    // La rue existe, mais pas dans ce code postal
    @Test
    void refuseUneRueDUnAutreCodePostal() {
        photon.expect(requestTo(startsWith("http://photon.test/api/")))
                .andRespond(withSuccess(reponse(lieu("Rue Saint-Gilles", "4000", "Liège")),
                        MediaType.APPLICATION_JSON));

        assertThat(service.existe("Rue Saint-Gilles 12", "5000")).isFalse();
    }

    @Test
    void sansNomDeRueNAppellePasPhoton() {
        photon.expect(never(), requestTo(startsWith("http://photon.test/api/")));

        assertThat(service.existe("12", "4000")).isFalse();
        assertThat(service.existe("rue haute", "40")).isFalse();
        photon.verify();
    }

    // ---------- Secours : Nominatim quand Photon est en panne ----------

    private static String nominatimLieu(String route, String codePostal) {
        return """
                {"name":"%s","addresstype":"road","address":{"road":"%s","postcode":"%s","country_code":"be"}}"""
                .formatted(route, route, codePostal);
    }

    @Test
    void demandeANominatimSiPhotonEstEnPanne() {
        photon.expect(requestTo(startsWith("http://photon.test/api/")))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        nominatim.expect(requestTo(startsWith("http://nominatim.test/search")))
                .andExpect(queryParam("street", "Nieuwstraat"))
                .andExpect(queryParam("postalcode", "1000"))
                .andExpect(queryParam("countrycodes", "be"))
                .andExpect(header("User-Agent", startsWith("TshirtShop-FACE")))
                .andRespond(withSuccess("[" + nominatimLieu("Rue Neuve - Nieuwstraat", "1000") + "]",
                        MediaType.APPLICATION_JSON));

        assertThat(service.existe("Nieuwstraat 12", "1000")).isTrue();
        nominatim.verify();
    }

    @Test
    void nominatimRefuseAussiUneRueInventee() {
        photon.expect(requestTo(startsWith("http://photon.test/api/")))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        nominatim.expect(requestTo(startsWith("http://nominatim.test/search")))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        assertThat(service.existe("rue du bonbon 4", "1070")).isFalse();
    }

    // Photon et Nominatim en panne : la rue n'est pas jugée (AdresseService
    // laisse alors passer)
    @Test
    void existeLeveUneExceptionDedieeSiLesDeuxServicesSontEnPanne() {
        photon.expect(requestTo(startsWith("http://photon.test/api/")))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        nominatim.expect(requestTo(startsWith("http://nominatim.test/search")))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> service.existe("rue haute", "4000"))
                .isInstanceOf(RechercheRueIndisponibleException.class);
    }

    // Les suggestions ne passent jamais par Nominatim (ses règles
    // interdisent l'autocomplétion)
    @Test
    void lesSuggestionsNAppellentPasNominatim() {
        photon.expect(requestTo(startsWith("http://photon.test/api/")))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        nominatim.expect(never(), requestTo(startsWith("http://nominatim.test/")));

        assertThatThrownBy(() -> service.suggestions("rue du pont", "4000"))
                .isInstanceOf(RechercheRueIndisponibleException.class);
        nominatim.verify();
    }

    @Test
    void cleRendLesNomsComparables() {
        assertThat(RueService.cle("Av. Saint-Gilles")).isEqualTo("avenue saint gilles");
        assertThat(RueService.cle("Chée de Louvain")).isEqualTo("chaussee de louvain");
        assertThat(RueService.cle("Rue du 11 Novembre")).isEqualTo(RueService.cle("rue du 11 novembre 4"));
        assertThat(RueService.cle("Boulevard d’Avroy")).isEqualTo("boulevard d avroy");
    }
}
