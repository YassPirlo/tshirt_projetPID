package com.example.demo.controller;

import com.example.demo.service.RueService;
import com.example.demo.service.RueService.Rue;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// GET /api/rues?q=saint gi&codePostal=4000
//   -> [{"nom": "Rue Saint-Gilles", "codePostal": "4000", "ville": "Liège"}]
//
// Le champ « Adresse » l'appelle pendant la frappe pour proposer des rues.
// Public, comme /api/localites : un nom de rue n'a rien de personnel.
// Moins de 3 lettres : liste vide, sans appeler Photon.
// Photon indisponible : 502 (voir GestionnaireErreurs).
@RestController
public class RueController {

    private final RueService rueService;

    public RueController(RueService rueService) {
        this.rueService = rueService;
    }

    @GetMapping("/api/rues")
    public List<Rue> rues(@RequestParam(defaultValue = "") String q,
                          @RequestParam(defaultValue = "") String codePostal) {
        return rueService.suggestions(q, codePostal);
    }
}
