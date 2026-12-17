package com.stageflow.config;

import java.util.Set;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConfigurationProperties("stageflow.mail")
@Getter
@Setter
public class ConventionMailConfig {
    public enum Mode { LOG, SMTP }
    public enum Securite { STARTTLS, TLS, LOCAL }

    private Mode mode = Mode.LOG;
    private Securite securite = Securite.STARTTLS;
    private String host = "";
    private int port = 587;
    private String username = "";
    private String password = "";
    private String from = "";
    private boolean auth = true;
    private boolean ccEntreprise = true;
    private int connexionMs = 5000;
    private int lectureMs = 20000;
    private int ecritureMs = 20000;

    public boolean simulation() {
        return mode == Mode.LOG;
    }

    public boolean configurationValide() {
        return mode == Mode.SMTP && !host.isBlank() && port > 0 && port <= 65535
                && !from.isBlank() && connexionMs > 0 && lectureMs > 0 && ecritureMs > 0
                && (!auth || (!username.isBlank() && !password.isBlank()))
                && (securite != Securite.LOCAL || (!auth && Set.of("127.0.0.1", "::1").contains(host)));
    }

    @Bean
    JavaMailSender transportConventions() {
        var client = new JavaMailSenderImpl();
        client.setHost(host);
        client.setPort(port);
        if (auth) {
            client.setUsername(username);
            client.setPassword(password);
        }
        var props = client.getJavaMailProperties();
        props.setProperty("mail.smtp.auth", Boolean.toString(auth));
        props.setProperty("mail.smtp.starttls.enable", Boolean.toString(securite == Securite.STARTTLS));
        props.setProperty("mail.smtp.starttls.required", Boolean.toString(securite == Securite.STARTTLS));
        props.setProperty("mail.smtp.ssl.enable", Boolean.toString(securite == Securite.TLS));
        props.setProperty("mail.smtp.ssl.checkserveridentity", "true");
        props.setProperty("mail.smtp.connectiontimeout", Integer.toString(connexionMs));
        props.setProperty("mail.smtp.timeout", Integer.toString(lectureMs));
        props.setProperty("mail.smtp.writetimeout", Integer.toString(ecritureMs));
        props.setProperty("mail.smtp.sendpartial", "false");
        props.setProperty("mail.smtp.quitwait", "false");
        return client;
    }

    @Bean
    ThreadPoolTaskScheduler planificateurConventions() {
        var planificateur = new ThreadPoolTaskScheduler();
        planificateur.setPoolSize(1);
        planificateur.setThreadNamePrefix("conventions-");
        planificateur.setWaitForTasksToCompleteOnShutdown(true);
        planificateur.setAwaitTerminationSeconds(25);
        return planificateur;
    }
}
