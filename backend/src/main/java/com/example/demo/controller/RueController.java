package com.example.demo.controller;

import com.example.demo.service.LimiteurEssais;
import com.example.demo.service.RueService;
import com.example.demo.service.RueService.Rue;
import com.example.demo.service.TropDEssaisException;
import jakarta.servlet.http.HttpServletRequest;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;

// GET /api/rues?q=saint gi&codePostal=4000
//   -> [{"nom": "Rue Saint-Gilles", "codePostal": "4000", "ville": "Liège"}]
//
// GET /api/rues/existe?adresse=rue neuve 12&codePostal=1000
//   -> {"existe": true}
//
// Le champ « Adresse » appelle la première pendant la frappe pour proposer
// des rues, et la seconde quand on quitte le champ, pour afficher tout de
// suite l'erreur « rue introuvable » (le back la refuse de toute façon à
// l'envoi du formulaire).
// Public, comme /api/localites : un nom de rue n'a rien de personnel.
// Moins de 3 lettres : liste vide, sans appeler Photon.
// Photon indisponible : 502 (voir GestionnaireErreurs).
//
// Route publique qui appelle un service extérieur : sans limite, n'importe
// qui pourrait se servir de notre serveur comme relais vers Photon. D'où
// 60 appels par minute et par adresse IP au plus (429 au-delà), et une
// saisie de 100 caractères au plus (RueService). Une personne qui tape
// son adresse en fait une dizaine.
@RestController
public class RueController {

    static final int APPELS_PAR_MINUTE = 60;
    static final String TROP_D_APPELS = "Trop de recherches de rues, réessayez dans une minute";

    private final RueService rueService;
    private final LimiteurEssais limiteur =
            new LimiteurEssais(APPELS_PAR_MINUTE, Duration.ofMinutes(1), Clock.systemUTC());

    public RueController(RueService rueService) {
        this.rueService = rueService;
    }

    @GetMapping("/api/rues")
    public List<Rue> rues(@RequestParam(defaultValue = "") String q,
                          @RequestParam(defaultValue = "") String codePostal,
                          HttpServletRequest requete) {
        String ip = requete.getRemoteAddr();
        if (limiteur.depasse(ip)) {
            throw new TropDEssaisException(TROP_D_APPELS, limiteur.duree());
        }
        limiteur.compter(ip);
        return rueService.suggestions(q, codePostal);
    }

    @GetMapping("/api/rues/existe")
    public Map<String, Boolean> existe(@RequestParam(defaultValue = "") String adresse,
                                       @RequestParam(defaultValue = "") String codePostal,
                                       HttpServletRequest requete) {
        String ip = requete.getRemoteAddr();
        if (limiteur.depasse(ip)) {
            throw new TropDEssaisException(TROP_D_APPELS, limiteur.duree());
        }
        limiteur.compter(ip);
        return Map.of("existe", rueService.existe(adresse, codePostal));
    }
}
