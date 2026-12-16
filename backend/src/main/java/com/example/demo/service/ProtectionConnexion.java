package com.example.demo.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.Locale;

// Freine les attaques par force brute sur le formulaire de connexion (US4).
//
// Deux compteurs d'échecs, sur 15 minutes :
//  - par email : 5 échecs bloquent cet email, même si le 6e essai a le bon
//    mot de passe. Protège un compte précis ;
//  - par adresse IP : 20 échecs bloquent cette adresse, tous emails
//    confondus. Freine celui qui essaie un mot de passe courant sur
//    beaucoup de comptes.
// Une connexion réussie remet le compteur de l'email à zéro.
//
// La réponse est la même que le compte existe ou non : le blocage ne
// révèle donc pas quels emails ont un compte.
//
// L'adresse IP est celle de la connexion (getRemoteAddr), jamais l'en-tête
// X-Forwarded-For, que n'importe qui peut écrire. En développement, tout
// passe par le proxy de Vite : tous les navigateurs ont alors 127.0.0.1.
@Component
public class ProtectionConnexion {

    static final String TROP_D_ESSAIS =
            "Trop d'essais de connexion. Réessayez dans 15 minutes.";

    private final LimiteurEssais parEmail;
    private final LimiteurEssais parIp;

    @Autowired
    public ProtectionConnexion(@Value("${connexion.echecs-max-email:5}") int maxEmail,
                               @Value("${connexion.echecs-max-ip:20}") int maxIp) {
        this(maxEmail, maxIp, Clock.systemUTC());
    }

    // Pour les tests : une horloge qu'on avance à la main
    ProtectionConnexion(int maxEmail, int maxIp, Clock horloge) {
        Duration quinzeMinutes = Duration.ofMinutes(15);
        this.parEmail = new LimiteurEssais(maxEmail, quinzeMinutes, horloge);
        this.parIp = new LimiteurEssais(maxIp, quinzeMinutes, horloge);
    }

    // À appeler AVANT de vérifier le mot de passe
    public void verifierAutorise(String email, String ip) {
        if (parEmail.depasse(cle(email)) || parIp.depasse(ip)) {
            throw new TropDEssaisException(TROP_D_ESSAIS, parEmail.duree());
        }
    }

    public void echec(String email, String ip) {
        parEmail.compter(cle(email));
        parIp.compter(ip);
    }

    public void reussite(String email) {
        parEmail.oublier(cle(email));
    }

    // Même normalisation que l'email enregistré : Marie@Mail.be et
    // marie@mail.be comptent ensemble
    private static String cle(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
