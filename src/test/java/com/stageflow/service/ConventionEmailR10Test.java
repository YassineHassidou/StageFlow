package com.stageflow.service;

import static com.stageflow.service.ConventionEmailService.Resultat.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.stageflow.config.ConventionMailConfig;
import com.stageflow.service.ConventionEmailService.Message;
import com.stageflow.service.ConventionEnvoiService.Tentative;
import jakarta.mail.Multipart;
import jakarta.mail.internet.MimeMessage;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

class ConventionEmailR10Test {
    final JavaMailSender transport = mock(JavaMailSender.class);
    final ConventionMailConfig config = new ConventionMailConfig();
    final ConventionEmailService service = new ConventionEmailService(config,transport);
    final MimeMessage mime = new JavaMailSenderImpl().createMimeMessage();

    ConventionEmailR10Test() {
        config.setMode(ConventionMailConfig.Mode.SMTP);
        config.setHost("127.0.0.1");
        config.setAuth(false);
        config.setFrom("stageflow@example.test");
        when(transport.createMimeMessage()).thenReturn(mime);
    }

    Message message(String adresse, int taille) {
        return new Message(adresse,"entreprise@example.test",null,null,null,null,null,null,
                new ConventionService.Telechargement("convention.pdf",new byte[taille]),false);
    }

    @Test void aucunDoublonEtDatesAbsentes() throws Exception {
        assertThat(service.envoyer(message("Entreprise@example.test",1))).isEqualTo(ACCEPTE);
        assertThat(mime.getAllRecipients()).hasSize(1);
        var corps = (Multipart)mime.getContent();
        var textes = (Multipart)corps.getBodyPart(0).getContent();
        for (int i=0; i<2; i++) {
            assertThat(textes.getBodyPart(i).getContent().toString()).contains("À définir")
                    .doesNotContain("null","undefined");
        }
    }

    @ParameterizedTest
    @ValueSource(strings={"", "invalide", "a@example.test,b@example.test", "a@example.test\r\nBcc: b@example.test"})
    void adressesRefusees(String adresse) {
        assertThat(service.envoyer(message(adresse,1))).isEqualTo(DESTINATAIRE);
        verifyNoInteractions(transport);
    }

    @Test void authentificationRefusee() {
        doThrow(new MailAuthenticationException("secret")).when(transport).send(mime);
        assertThat(service.envoyer(message("a@example.test",1))).isEqualTo(AUTHENTIFICATION);
        assertThat(AUTHENTIFICATION.erreur).doesNotContain("secret");
    }

    @Test void delaiDepasseSansAccuse() {
        doThrow(new MailSendException("secret",new SocketTimeoutException())).when(transport).send(mime);
        assertThat(service.envoyer(message("a@example.test",1))).isEqualTo(INCERTAIN);
        verify(transport,times(1)).send(mime);
    }

    @Test void connexionRefusee() {
        doThrow(new MailSendException("secret",new ConnectException())).when(transport).send(mime);
        assertThat(service.envoyer(message("a@example.test",1))).isEqualTo(INDISPONIBLE);
    }

    @Test void localRefuseUnServeurDistantEtLesSecrets() {
        config.setSecurite(ConventionMailConfig.Securite.LOCAL);
        config.setHost("smtp.example.test");
        assertThat(service.envoyer(message("a@example.test",1))).isEqualTo(CONFIGURATION);
        config.setHost("127.0.0.1");
        config.setAuth(true);
        config.setUsername("test");
        config.setPassword("fictif");
        assertThat(service.envoyer(message("a@example.test",1))).isEqualTo(CONFIGURATION);
        verifyNoInteractions(transport);
    }

    @Test void apresAcceptationNeJamaisRenvoyerPourReparerLaBase() {
        var suivi = mock(ConventionEnvoiService.class);
        var tentative = new Tentative(42,1);
        when(suivi.prochaines()).thenReturn(List.of(42L));
        when(suivi.reserver(42)).thenReturn(Optional.of(tentative));
        when(suivi.preparer(tentative)).thenReturn(Optional.of(message("a@example.test",1)));
        doThrow(new IllegalStateException("stockage")).when(suivi).terminer(tentative,ACCEPTE);
        new ConventionEnvoiProcessor(suivi,service).traiter();
        verify(transport,times(1)).send(mime);
        verify(suivi).terminer(tentative,INCERTAIN);
    }
}
