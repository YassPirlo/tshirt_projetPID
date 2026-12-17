package com.example.demo.controller;

import com.example.demo.service.RechercheRueIndisponibleException;
import com.example.demo.service.RueService;
import com.example.demo.service.RueService.Rue;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RueController.class)
class RueControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RueService rueService;

    @Test
    void renvoieLesRuesProposees() throws Exception {
        when(rueService.suggestions("saint gi", "4000"))
                .thenReturn(List.of(new Rue("Rue Saint-Gilles", "4000", "Liège")));

        mockMvc.perform(get("/api/rues").param("q", "saint gi").param("codePostal", "4000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nom").value("Rue Saint-Gilles"))
                .andExpect(jsonPath("$[0].codePostal").value("4000"))
                .andExpect(jsonPath("$[0].ville").value("Liège"));
    }

    @Test
    void sansParametreRenvoieUneListeVide() throws Exception {
        when(rueService.suggestions("", "")).thenReturn(List.of());

        mockMvc.perform(get("/api/rues"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // Pas plus de 60 recherches par minute depuis une même adresse IP
    @Test
    void limiteLeNombreDAppelsParAdresseIp() throws Exception {
        when(rueService.suggestions("rue", "")).thenReturn(List.of());
        for (int i = 0; i < RueController.APPELS_PAR_MINUTE; i++) {
            mockMvc.perform(get("/api/rues").param("q", "rue")
                            .with(r -> { r.setRemoteAddr("203.0.113.20"); return r; }))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(get("/api/rues").param("q", "rue")
                        .with(r -> { r.setRemoteAddr("203.0.113.20"); return r; }))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value(RueController.TROP_D_APPELS));
        // Une autre adresse n'est pas touchée
        mockMvc.perform(get("/api/rues").param("q", "rue")
                        .with(r -> { r.setRemoteAddr("203.0.113.21"); return r; }))
                .andExpect(status().isOk());
    }

    // Photon en panne : 502 avec un message, le front s'en passe
    @Test
    void photonIndisponibleDonne502() throws Exception {
        when(rueService.suggestions("rue", "4000"))
                .thenThrow(new RechercheRueIndisponibleException(new RuntimeException("délai")));

        mockMvc.perform(get("/api/rues").param("q", "rue").param("codePostal", "4000"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message").value("Les suggestions de rues sont momentanément indisponibles"));
    }

    @Test
    void ditSiLaRueExiste() throws Exception {
        when(rueService.existe("rue mbayo 123", "1070")).thenReturn(false);
        when(rueService.existe("Rue Haute 12", "4000")).thenReturn(true);

        mockMvc.perform(get("/api/rues/existe").param("adresse", "rue mbayo 123").param("codePostal", "1070"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.existe").value(false));
        mockMvc.perform(get("/api/rues/existe").param("adresse", "Rue Haute 12").param("codePostal", "4000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.existe").value(true));
    }

    @Test
    void existeRepond502SiPhotonEstEnPanne() throws Exception {
        when(rueService.existe("Rue Haute 12", "4000"))
                .thenThrow(new RechercheRueIndisponibleException(new RuntimeException("panne")));

        mockMvc.perform(get("/api/rues/existe").param("adresse", "Rue Haute 12").param("codePostal", "4000"))
                .andExpect(status().isBadGateway());
    }
}
