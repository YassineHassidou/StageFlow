package com.stageflow.service;

import com.stageflow.config.ConventionMailConfig;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

@Service
@RequiredArgsConstructor
@Slf4j
public class ConventionEmailService {
    private final ConventionMailConfig config;
    private final JavaMailSender transport;

    public record Message(String etudiant, String entreprise, String nom, String societe, String titre,
                          LocalDate debut, LocalDate fin, LocalDate confirmation,
                          ConventionService.Telechargement pdf, boolean simulation) {
        @Override public String toString() { return "Convention privée"; }
    }

    public enum Resultat {
        ACCEPTE(null), SIMULE(null),
        CONFIGURATION("Configuration SMTP invalide. Vérifiez les paramètres de messagerie."),
        AUTHENTIFICATION("Authentification SMTP refusée. Vérifiez les paramètres de messagerie."),
        DESTINATAIRE("Compte inaccessible ou adresse du destinataire invalide."),
        DOCUMENT("Convention associée absente, illisible ou altérée."),
        PREPARATION("Impossible de préparer le message de convention."),
        INDISPONIBLE("Connexion au serveur de messagerie impossible."),
        TAILLE("Message trop volumineux pour le serveur de messagerie."),
        REFUS("Le serveur de messagerie a refusé le message ou un destinataire."),
        INCERTAIN("Résultat incertain. Vérifiez les envois auprès du serveur avant de relancer.");

        final String erreur;
        Resultat(String erreur) { this.erreur = erreur; }
    }

    public Resultat envoyer(Message m) {
        if (m.simulation() != config.simulation()) return Resultat.CONFIGURATION;
        if (!valide(m.etudiant()) || (config.isCcEntreprise() && !valide(m.entreprise()))) {
            return Resultat.DESTINATAIRE;
        }
        if (m.simulation()) {
            log.info("Convention simulée en mode LOG. Aucun e-mail transmis.");
            return Resultat.SIMULE;
        }
        if (!config.configurationValide() || !valide(config.getFrom())) return Resultat.CONFIGURATION;
        MimeMessage message;
        try {
            message = transport.createMimeMessage();
            var aide = new MimeMessageHelper(message, MimeMessageHelper.MULTIPART_MODE_MIXED,
                    StandardCharsets.UTF_8.name());
            aide.setFrom(config.getFrom());
            aide.setTo(m.etudiant());
            if (config.isCcEntreprise() && !m.etudiant().equalsIgnoreCase(m.entreprise())) {
                aide.setCc(m.entreprise());
            }
            aide.setSubject("StageFlow | Confirmation de votre stage et convention");
            aide.setText(texte(m), html(m));
            aide.addAttachment(m.pdf().nom(), new ByteArrayResource(m.pdf().contenu()), "application/pdf");
            // Même un PDF entièrement ASCII est binaire. Le mode 7bit réécrit les fins de ligne.
            var parties = aide.getRootMimeMultipart();
            parties.getBodyPart(parties.getCount() - 1).setHeader("Content-Transfer-Encoding", "base64");
        } catch (MessagingException | RuntimeException e) {
            return Resultat.PREPARATION;
        }
        try {
            transport.send(message);
            return Resultat.ACCEPTE;
        } catch (MailAuthenticationException e) {
            return Resultat.AUTHENTIFICATION;
        } catch (MailSendException e) {
            for (Exception cause : e.getMessageExceptions()) {
                if (cause instanceof jakarta.mail.SendFailedException refus && refus.getValidSentAddresses() == null) {
                    // Seul le code de réponse est interprété. Le texte du serveur reste privé.
                    String reponse = refus.getMessage();
                    if (reponse != null && (reponse.startsWith("552 5.3.4") || reponse.startsWith("552 5.2.3"))) {
                        return Resultat.TAILLE;
                    }
                    if (refus.getInvalidAddresses() != null || (reponse != null && reponse.matches("(?s)[45][0-9]{2} .*"))) {
                        return Resultat.REFUS;
                    }
                }
            }
            // Sans réponse définitive après DATA, une nouvelle soumission pourrait faire doublon.
            return e.contains(java.net.ConnectException.class) || e.contains(java.net.UnknownHostException.class)
                    ? Resultat.INDISPONIBLE : Resultat.INCERTAIN;
        } catch (RuntimeException e) {
            return Resultat.INCERTAIN;
        }
    }

    private static boolean valide(String adresse) {
        if (adresse == null || adresse.isBlank() || adresse.contains("\r") || adresse.contains("\n")) return false;
        try {
            var boite = new InternetAddress(adresse, true);
            boite.validate();
            return !boite.isGroup() && boite.getAddress().equals(adresse);
        } catch (AddressException e) {
            return false;
        }
    }

    private static String date(LocalDate date) {
        return date == null ? "À définir" : date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }

    private static String valeur(String texte) {
        return texte == null || texte.isBlank() ? "Non renseigné" : texte.strip();
    }

    private static String texte(Message m) {
        return """
                Bonjour %s,

                L’administration a confirmé votre stage.

                Entreprise : %s
                Intitulé : %s
                Début prévu : %s
                Fin prévue : %s
                Confirmation : %s

                Votre convention officielle de stage est jointe à cet e-mail.
                Vous pouvez aussi la télécharger dans « Mes candidatures » depuis votre espace étudiant StageFlow.

                Nous vous souhaitons une excellente expérience professionnelle.

                Cordialement,
                L’équipe StageFlow
                """.formatted(valeur(m.nom()), valeur(m.societe()), valeur(m.titre()),
                        date(m.debut()), date(m.fin()), date(m.confirmation()));
    }

    private static String html(Message m) {
        return """
                <!doctype html><html lang="fr"><head><meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1"></head>
                <body style="margin:0;background:#f1f6fd;color:#183858;font:16px/1.5 Arial,sans-serif">
                <div style="max-width:590px;margin:20px auto;background:white;border-top:6px solid #3A8DFF;padding:24px">
                <strong style="color:#1359ae;font-size:21px">StageFlow</strong>
                <h1 style="font-size:24px">Votre stage est confirmé</h1>
                <p>Bonjour %s,</p><p>L’administration a confirmé votre stage.</p>
                <table role="presentation" style="width:100%%;background:#f1f6fd;padding:12px">
                <tr><td>Entreprise</td><td><b>%s</b></td></tr>
                <tr><td>Intitulé</td><td>%s</td></tr>
                <tr><td>Début prévu</td><td>%s</td></tr>
                <tr><td>Fin prévue</td><td>%s</td></tr>
                <tr><td>Confirmation</td><td>%s</td></tr></table>
                <p>Votre convention officielle de stage est jointe à cet e-mail.
                Vous pouvez aussi la télécharger dans <b>Mes candidatures</b> depuis votre espace étudiant StageFlow.</p>
                <p>Nous vous souhaitons une excellente expérience professionnelle.</p>
                <p>Cordialement,<br>L’équipe StageFlow</p></div></body></html>
                """.formatted(HtmlUtils.htmlEscape(valeur(m.nom())), HtmlUtils.htmlEscape(valeur(m.societe())),
                        HtmlUtils.htmlEscape(valeur(m.titre())), date(m.debut()), date(m.fin()), date(m.confirmation()));
    }
}
