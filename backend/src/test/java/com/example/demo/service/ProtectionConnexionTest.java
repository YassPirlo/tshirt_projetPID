package com.example.demo.service;

import com.example.demo.support.HorlogeReglable;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProtectionConnexionTest {

    private static final String IP = "203.0.113.7";

    private final HorlogeReglable horloge = new HorlogeReglable();
    private final ProtectionConnexion protection = new ProtectionConnexion(5, 20, horloge);

    private void echouer(String email, int fois) {
        for (int i = 0; i < fois; i++) {
            protection.echec(email, IP);
        }
    }

    @Test
    void bloqueUnEmailApres5Echecs() {
        echouer("marie@mail.be", 4);
        assertThatCode(() -> protection.verifierAutorise("marie@mail.be", IP)).doesNotThrowAnyException();

        echouer("marie@mail.be", 1);
        assertThatThrownBy(() -> protection.verifierAutorise("marie@mail.be", IP))
                .isInstanceOf(TropDEssaisException.class)
                .hasMessage(ProtectionConnexion.TROP_D_ESSAIS);
    }

    // Comme l'email enregistré : majuscules et espaces ne comptent pas
    @Test
    void lesVariantesDeLEmailComptentEnsemble() {
        echouer("Marie@Mail.be", 3);
        echouer("  marie@mail.be ", 2);

        assertThatThrownBy(() -> protection.verifierAutorise("MARIE@MAIL.BE", "198.51.100.1"))
                .isInstanceOf(TropDEssaisException.class);
    }

    // Un mot de passe courant essayé sur beaucoup de comptes
    @Test
    void bloqueUneAdresseIpApres20EchecsTousEmailsConfondus() {
        for (int i = 0; i < 20; i++) {
            protection.echec("compte" + i + "@mail.be", IP);
        }

        assertThatThrownBy(() -> protection.verifierAutorise("nouveau@mail.be", IP))
                .isInstanceOf(TropDEssaisException.class);
        assertThatCode(() -> protection.verifierAutorise("nouveau@mail.be", "198.51.100.1"))
                .doesNotThrowAnyException();
    }

    @Test
    void uneConnexionReussieRemetLEmailAZero() {
        echouer("marie@mail.be", 4);

        protection.reussite("marie@mail.be");
        echouer("marie@mail.be", 4);

        assertThatCode(() -> protection.verifierAutorise("marie@mail.be", IP)).doesNotThrowAnyException();
    }

    @Test
    void leBlocageDure15Minutes() {
        echouer("marie@mail.be", 5);

        horloge.avancer(Duration.ofMinutes(14).plusSeconds(59));
        assertThatThrownBy(() -> protection.verifierAutorise("marie@mail.be", IP))
                .isInstanceOf(TropDEssaisException.class);

        horloge.avancer(Duration.ofSeconds(1));
        assertThatCode(() -> protection.verifierAutorise("marie@mail.be", IP)).doesNotThrowAnyException();
    }
}
