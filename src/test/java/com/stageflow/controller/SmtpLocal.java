package com.stageflow.controller;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** Serveur SMTP sans relais. Ne conserve les messages que dans la mémoire du test. */
final class SmtpLocal implements AutoCloseable {
    enum Reponse { ACCEPTER, INDISPONIBLE, TROP_LOURD, COUPER_APRES_DATA, ATTENDRE }
    record Capture(List<String> enveloppe, MimeMessage message) {}

    final BlockingQueue<Capture> captures = new LinkedBlockingQueue<>();
    final CountDownLatch autoriser = new CountDownLatch(1);
    volatile Reponse reponse = Reponse.ACCEPTER;
    private final ServerSocket serveur;
    private final ExecutorService fil = Executors.newSingleThreadExecutor();
    private final Future<?> traitement;

    SmtpLocal() {
        try {
            serveur = new ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        traitement = fil.submit(() -> {
            while (!serveur.isClosed()) {
                try (Socket client = serveur.accept()) {
                    client.setSoTimeout(15000);
                    dialogue(client, reponse);
                } catch (SocketException e) {
                    if (!serveur.isClosed()) throw e;
                }
            }
            return null;
        });
    }

    int port() { return serveur.getLocalPort(); }

    private void dialogue(Socket client, Reponse mode) throws Exception {
        var encodage = StandardCharsets.ISO_8859_1;
        var entree = new BufferedReader(new InputStreamReader(client.getInputStream(), encodage));
        var sortie = new PrintWriter(client.getOutputStream(), true, encodage);
        if (mode == Reponse.INDISPONIBLE) {
            sortie.print("421 Service indisponible\r\n");
            sortie.flush();
            return;
        }
        sortie.printf("220 localhost\r\n");
        var destinataires = new ArrayList<String>();
        for (String ligne; (ligne = entree.readLine()) != null;) {
            if (ligne.startsWith("QUIT")) {
                sortie.printf("221 fin\r\n");
                return;
            }
            if (ligne.startsWith("RCPT TO:")) destinataires.add(ligne.substring(8).strip());
            if ("DATA".equals(ligne)) {
                sortie.printf("354 message\r\n");
                var brut = new ByteArrayOutputStream();
                while (!(ligne = entree.readLine()).equals(".")) {
                    if (ligne.startsWith(".")) ligne = ligne.substring(1);
                    brut.write((ligne + "\r\n").getBytes(encodage));
                }
                captures.add(new Capture(List.copyOf(destinataires), new MimeMessage(
                        Session.getInstance(new Properties()), new ByteArrayInputStream(brut.toByteArray()))));
                if (mode == Reponse.COUPER_APRES_DATA) return;
                if (mode == Reponse.ATTENDRE) autoriser.await(15, TimeUnit.SECONDS);
                if (mode == Reponse.TROP_LOURD) {
                    sortie.printf("552 5.3.4 trop volumineux SECRET_FOURNISSEUR\r\n");
                    continue;
                }
            }
            sortie.printf("250 localhost\r\n");
        }
    }

    @Override public void close() throws Exception {
        autoriser.countDown();
        serveur.close();
        fil.shutdown();
        traitement.get(20, TimeUnit.SECONDS);
    }
}
