# StageFlow — Rapport R10 backend et contrat frontend

## Périmètre livré

Le PUT de confirmation R9 enregistre automatiquement une demande de courriel. Le suivi administratif expose son résultat, ses dates, le nombre de tentatives et un diagnostic contrôlé. La relance réutilise la convention historique et les coordonnées actuelles des comptes. L’administrateur conserve une seule action de confirmation. Les listes existantes permettent de retrouver le résultat asynchrone.

Le dépôt présentait déjà des modifications locales R1 à R9, les fichiers de données H2 modifiés et une première implémentation de R10. La validation de départ porte sur cet état réel. Aucun reset, commit ou push. Aucun changement des deux projets de référence ou du frontend StageFlow. Les essais utilisent uniquement des bases en mémoire, des répertoires temporaires, des comptes fictifs et un serveur de capture sans relais ou un transport simulé.

### Inventaire

Les chemins Java de production sont relatifs à `src/main/java/com/stageflow/`.

| Fichiers R10 déjà présents au démarrage | Rôle |
|---|---|
| config/ConventionMailConfig.java | Liaison des variables, transport JavaMailSender, chiffrement et planificateur |
| entity/StatutEnvoiConvention.java | Enum séparé du cycle des stages |
| entity/Candidature.java, repository/CandidatureRepository.java | État persistant, index, recherche et verrou de réservation |
| dto/AdminCandidatureResponse.java, controller/AdminController.java | Contrat administratif et POST de relance |
| service/ConventionService.java, service/ConventionStorageService.java | Relecture et intégrité du document lié, sans nouveau repository de document |
| pom.xml, src/main/resources/application.properties, src/main/resources/schema.sql | Spring Boot Mail, variables, mode de test LOG et migration |

**Fichiers existants modifiés pendant cette intervention**

- `service/AdminService.java` protège la suppression concurrente et refuse la substitution d’une simulation à la relance d’un échec réel.
- `service/ConventionEnvoiService.java` relit le dossier après les verrous de comptes, y compris pour une suppression entreprise sans copie.
- `service/ConventionEmailService.java` classe les refus explicites et les dépassements de taille sans divulguer le retour serveur.
- `service/ConventionEnvoiProcessor.java` conserve un résultat connu si une seconde écriture est nécessaire et signale l’incertitude après acceptation.
- `exception/ApiExceptionHandler.java` normalise les paramètres invalides et les erreurs inattendues des trois routes de suivi.
- `src/test/java/com/stageflow/service/AdminServiceTest.java` fournit le mock EntityManager requis par le verrou de suppression. Les assertions existantes sont conservées.
- `docs/API-REPRISE.md`, `README.md` et `postman/StageFlow.postman_collection.json` documentent le fonctionnement et les essais.

**Fichiers créés pendant cette intervention**

- `src/test/java/com/stageflow/controller/DossierR10.java` et `SmtpLocal.java` dans le même dossier fournissent les données, appels HTTP MockMvc et capture SMTP locale.
- `StageFlowR10IntegrationTest.java`, `StageFlowR10RepriseTest.java` et `StageFlowR10SmtpTest.java` dans ce dossier couvrent les transactions, droits, migration, concurrence, reprise et messages réels sur la boucle locale.
- `src/test/java/com/stageflow/service/ConventionEmailR10Test.java` couvre les erreurs injectées avec Mockito.
- `src/test/resources/r9-avant-envoi.sql` complète les jeux synthétiques R3 et R6 avec les données historiques R7 à R9.
- `StageFlow_R10_Rapport_et_contrat_API.md` regroupe le présent rapport et le contrat à transmettre.

La dépendance R10 `org.springframework.boot:spring-boot-starter-mail` figurait déjà dans le POM local, sous Spring Boot 4.2.0, Java 17. Aucune autre dépendance ajoutée. Le serveur de test repose sur ServerSocket, Jakarta Mail décode le MIME. Le stockage et la validation PDF restent ceux de R9. Aucun service de file externe.

## Analyse de la référence fonctionnelle

| Point vérifié dans le code Laravel et React | Choix StageFlow Spring |
|---|---|
| routes/api.php, middleware de rôle et AdminController::confirmConvention exigent un admin actif, une candidature acceptée et un PDF. Le contrôleur verrouille la candidature et le document puis programme le job après validation. | Unique PUT R9, une transaction incluant la demande. |
| EntrepriseController passe aussi directement à EN_COURS dès l’acceptation et programme le job si un fichier existe. Cela rend la confirmation admin incohérente pour ces dossiers. | Acceptation vers ACCEPTEE uniquement. L’admin confirme. |
| Jobs/SendConventionEmail.php recharge par ID, exige EN_COURS, un chemin local existant et les deux adresses. Mail::to vise l’étudiant avec cc entreprise obligatoire. | Copie activée par défaut et configurable. Le dossier peut être terminé au traitement ou à la relance. |
| Mail/ConventionMail.php utilise un objet intégrant le titre, la vue emails.convention et convention_path renommé convention.pdf. La vue Blade salue l’étudiant, précise offre, société et dates prévues, avec « à définir ». | Objet fixe « StageFlow \| Confirmation de votre stage et convention », versions texte et HTML, carte claire avec couleur #3A8DFF, date de confirmation et indication Mes candidatures. Pas de CNE, CNI, note, commentaire, jeton ou lien privé dans les champs du modèle. |
| Le remplacement Laravel supprime l’ancien fichier. L’entreprise télécharge le courant. | Conservation des versions immuables et du nom original sécurisé. Le courriel et les téléchargements étudiant et entreprise utilisent la référence R9 liée. |
| config/queue.php et .env.example indiquent une file database par défaut. config/mail.php et l’exemple sélectionnent log, avec paramètres SMTP dont 127.0.0.1 et port 2525. Le job fixe trois essais et un backoff déclaré de 60, 300, 900 secondes. | File persistée dans candidatures, traitement séquentiel borné et relance administrative explicite. LOG ne produit aucun faux ENVOYE. |
| Le job écrit ENVOYE après send, ECHEC à l’échec définitif pour EN_COURS. Le contrôleur traite les erreurs de mise en file. Les logs de référence peuvent inclure adresses ou exception. Le statut nullable est ajouté par migration. Aucun journal métier détaillé des tentatives ni rattrapage historique identifié. | Compteur et dernière tentative, diagnostics contrôlés. Les dossiers sans état ne sont jamais balayés. |
| Admin.jsx affiche le statut ou « non renseigné » et propose la relance sur ECHEC. services/admin.js appelle le POST admin. Entreprise.jsx télécharge la convention. Le POST Laravel impose EN_COURS, fichier disponible et ECHEC, sans réservation atomique explicite de la relance. | Verrou de relance, HTTP 202 et DTO complet. La réservation et le numéro de tentative protègent les travailleurs concurrents et les retours tardifs. |

Cette analyse décrit les chemins du code et les valeurs par défaut fournis. La configuration privée d’un déploiement Laravel et son trafic réel n’ont pas été examinés.

## Vérification et limites

Exécutions de `.\mvnw.cmd test` du 17 décembre 2026, contrôlées dans les résultats Maven Surefire.

| Périmètre | Réussis | Échecs | Erreurs | Ignorés |
|---|---:|---:|---:|---:|
| Suite initiale avant intervention, R1 à R9 | 215 | 0 | 0 | 0 |
| StageFlowR10IntegrationTest | 16 | 0 | 0 | 0 |
| StageFlowR10RepriseTest | 2 | 0 | 0 | 0 |
| StageFlowR10SmtpTest | 5 | 0 | 0 | 0 |
| ConventionEmailR10Test | 10 | 0 | 0 | 0 |
| **Suite finale complète** | **248** | **0** | **0** | **0** |

BUILD SUCCESS en 1 min 28 s pour la suite finale. Les 215 tests existants comprennent 190 tests R1 à R8 et 25 tests R9. Les 33 tests R10 s’y ajoutent. Les contrôles intermédiaires ont permis de corriger une assertion sur les entités HTML, la propagation des erreurs SQL de R7 et le mock de verrouillage R8.

**Parcours SMTP local réel**. Deux étudiants déposent une candidature avec CV et motivation par l’API, l’entreprise accepte pour la même offre à deux places. Comptes et offre sont préparés par JPA. L’administrateur dépose A, confirme le premier dossier, et le collecteur retarde volontairement sa réponse. La réponse HTTP, le contrôle de réservation, l’interdiction de modifier l’adresse pendant l’envoi et le refus de double confirmation sont vérifiés. Le test contrôle l’enveloppe SMTP, les en-têtes, le texte, le HTML échappé, les accents, les dates et les octets de A. Après dépôt de B, le serveur répond 421. Le second stage reste confirmé et B téléchargeable. Après dépôt de C et réattribution de l’ancienne adresse à un tiers, la relance vers la nouvelle adresse joint B. Une nouvelle relance est refusée. Les deux places sont conservées et les deux stages peuvent être évalués.

Les autres dialogues SMTP couvrent le refus 552 pour taille, la coupure après DATA, le nom accentué, un PDF R9 de 10 Mio comparé octet par octet et la relance d’un stage terminé avec une adresse tierce dans le corps ignorée. Le test de redémarrage recrée le contexte Spring sur la même H2 en mémoire et les fichiers temporaires. Le planificateur est retardé pour déclencher manuellement le balayage. A est encore joint après dépôt de B, sans copie entreprise. L’horodatage d’une réservation abandonnée est vieilli par SQL pour vérifier son expiration sans nouvel envoi.

**Contrôles sans serveur externe**. Les tests transactionnels couvrent la migration du schéma synthétique, les JWT révoqués, comptes bloqués, rôles, réservations simultanées, suppression avant traitement, absence ou corruption du PDF, échec d’écriture et rollback. Les PDF historiques du script SQL sont représentés par des métadonnées fictives. La lecture des véritables octets est exercée séparément avec PDFBox et les répertoires de test. Les tests Mockito simulent l’authentification refusée, la connexion refusée, le dépassement de délai et le défaut d’écriture après acceptation. Aucune authentification chez un fournisseur réel. La collection Postman a été analysée comme JSON et ses 12 scripts R10 compilés avec Node. Les requêtes n’ont pas été jouées dans Postman.

**Limites et suite**. La réservation de 15 minutes est une protection opérationnelle. Une perte d’accusé ou une interruption prolongée nécessite une vérification humaine. Le temps dépend du nombre de demandes et du fournisseur, avec un seul fil par instance. La conservation de toutes les versions PDF nécessite une sauvegarde cohérente de la base et du stockage. Vérifier dans un environnement autorisé les certificats, quotas, identifiants, limites MIME et politique de copie visible avant activation réelle. Aucun test de boîte finale, de lecture, de délivrabilité ou de panne physique du disque. La base H2 réelle n’a pas été migrée pendant les essais.

**Prérequis R11**. Intégrer le contrat ci-dessous au frontend R9, rejouer les parcours administrateur, étudiant et entreprise avec une capture locale, valider le traitement de l’incertitude et préparer la configuration du déploiement. R11 reste hors de cette intervention.

## R10 — Configuration et exploitation des envois

### Configuration Windows

Le mode par défaut est `LOG`. Aucun serveur de messagerie n’est nécessaire. Les variables ci-dessous alimentent `stageflow.mail.*` dans `src/main/resources/application.properties`. Redémarrer le backend après modification.

| Variable | Propriété après stageflow.mail. | Défaut | Usage |
|---|---|---|---|
| STAGEFLOW_MAIL_MODE | mode | LOG | LOG ou SMTP |
| STAGEFLOW_MAIL_HOST | host | vide | Nom du serveur |
| STAGEFLOW_MAIL_PORT | port | 587 | Port 1 à 65535 |
| STAGEFLOW_MAIL_FROM | from | vide | Adresse simple autorisée par le fournisseur |
| STAGEFLOW_MAIL_AUTH | auth | true | Authentification SMTP |
| STAGEFLOW_MAIL_USERNAME | username | vide | Requis avec AUTH=true |
| STAGEFLOW_MAIL_PASSWORD | password | vide | Requis avec AUTH=true, à fournir par le gestionnaire de secrets |
| STAGEFLOW_MAIL_SECURITY | securite | STARTTLS | STARTTLS obligatoire, TLS implicite ou LOCAL |
| STAGEFLOW_MAIL_CC_ENTREPRISE | cc-entreprise | true | Copie visible au compte entreprise lié |
| STAGEFLOW_MAIL_CONNECT_TIMEOUT_MS | connexion-ms | 5000 | Connexion, en millisecondes |
| STAGEFLOW_MAIL_READ_TIMEOUT_MS | lecture-ms | 20000 | Lecture, en millisecondes |
| STAGEFLOW_MAIL_WRITE_TIMEOUT_MS | ecriture-ms | 20000 | Écriture, en millisecondes |

Les délais doivent être positifs. Le planificateur accepte aussi les propriétés Spring `stageflow.mail.demarrage-ms` et `stageflow.mail.intervalle-ms`, toutes deux à 1000 ms par défaut. Aucun lien dans le message, donc aucune variable d’URL frontend à renseigner.

**Essai local isolé sous PowerShell**

1. Depuis le dossier du backend, exécuter `.\mvnw.cmd test`. Les tests démarrent eux-mêmes leur capture SMTP sans relais sur une adresse de boucle locale et un port dynamique. Pour R10 seul, utiliser `.\mvnw.cmd test "-Dtest=*R10*Test"`.
2. Pour un parcours manuel, démarrer un collecteur SMTP de test sans relais, par exemple Mailpit déjà installé avec `mailpit --smtp 127.0.0.1:1025 --listen 127.0.0.1:8025`. Ouvrir sa boîte locale sur `http://127.0.0.1:8025`. Utiliser uniquement des données fictives.
3. Dans un autre terminal PowerShell, lancer une instance isolée. La base en mémoire disparaît à l’arrêt. Conserver le terminal ouvert pendant l’essai.

```powershell
$env:STAGEFLOW_MAIL_MODE = 'SMTP'
$env:STAGEFLOW_MAIL_SECURITY = 'LOCAL'
$env:STAGEFLOW_MAIL_HOST = '127.0.0.1'
$env:STAGEFLOW_MAIL_PORT = '1025'
$env:STAGEFLOW_MAIL_AUTH = 'false'
$env:STAGEFLOW_MAIL_FROM = 'stageflow@example.test'
$env:STAGEFLOW_MAIL_CC_ENTREPRISE = 'true'
$env:SPRING_DATASOURCE_URL = 'jdbc:h2:mem:demo_r10;MODE=MySQL;DB_CLOSE_DELAY=-1'
$env:APP_UPLOAD_DIR = Join-Path $env:TEMP ([guid]::NewGuid().ToString())
$env:SERVER_PORT = '18080'
.\mvnw.cmd spring-boot:run
```

4. Définir `baseUrl` à `http://127.0.0.1:18080` dans Postman. Créer les comptes de test, une offre et une candidature acceptée. Utiliser le dossier R10. Interrompre seulement le collecteur pour simuler une panne, confirmer, vérifier le téléchargement, remplacer le PDF, rétablir le collecteur et relancer. Comparer la pièce capturée au fichier initial avec `Get-FileHash -Algorithm SHA256`. Ne pas exporter les valeurs privées des jetons.
5. Pour vérifier LOG, utiliser une autre instance jetable avec `$env:STAGEFLOW_MAIL_MODE = 'LOG'`. Fermer les terminaux d’essai à la fin. Les variables définies ici sont limitées au processus.

**Environnement SMTP autorisé**

Configurer explicitement l’hôte du fournisseur (exemple fictif `smtp.example.test`), FROM, AUTH, la copie, le port et le chiffrement avant de sélectionner SMTP. Sous Windows, définir les variables dans le processus du service, par exemple `$env:STAGEFLOW_MAIL_SECURITY = 'STARTTLS'` et `$env:STAGEFLOW_MAIL_PORT = '587'`, ou TLS implicite et port 465 selon le fournisseur. Injecter les identifiants au démarrage sans les écrire dans Git, les scripts ou l’historique du terminal. Vérifier le certificat, la taille admise après encodage MIME et les droits d’expédition. LOCAL est limité à 127.0.0.1 ou ::1, sans authentification. Aucun repli SMTP vers LOG. Une configuration incomplète produit un diagnostic générique dans le suivi. Une propriété Spring mal typée ou un mode inconnu peut empêcher le démarrage.

### Persistance, concurrence et reprise

Le PUT R9 verrouille l’offre et la candidature, contrôle le statut ACCEPTEE, vérifie la version courante R9 et enregistre en une transaction le lien immuable, la date, EN_COURS et la demande EN_ATTENTE. Une annulation les annule ensemble. L’acceptation entreprise ne programme aucun envoi. Une relance réserve la transition depuis ECHEC sous verrou d’écriture et vérifie le PDF lié.

Le planificateur dédié à un fil interroge uniquement les demandes validées, par lots de dix, avec une seconde de délai après chaque lot. La candidature sert de file durable. Aucune dépendance à un événement mémoire. La réservation relit sous verrou, incrémente le compteur et inscrit l’heure de début. Préparation et résultat ont leurs propres transactions. Le transport reçoit un instantané du message hors transaction. Seule la tentative encore réservée portant le même numéro peut terminer. Le balayage reprend une demande non réservée après redémarrage. Une réservation abandonnée depuis plus de 15 minutes passe en ECHEC lors du prochain passage, avec résultat incertain en SMTP. Aucun renvoi automatique.

Une erreur d’écriture du résultat donne lieu à une seconde écriture seule, avec incertitude si le transport avait accepté. Si les deux écritures échouent, la réservation persistante suit la même procédure d’expiration. Vérifier les journaux du fournisseur avant toute relance incertaine. La coupure après soumission peut avoir laissé un message accepté. Une relance volontaire peut produire un doublon. SMTP ne fournit ici ni garantie « exactement une fois », ni preuve de remise ou de lecture. Une demande en attente dont le mode a changé ne bascule pas silencieusement sur le nouveau transport.

Les adresses sont relues depuis les comptes liés à chaque tentative. L’étudiant actif est destinataire principal. L’entreprise de l’offre reçoit une copie visible si configurée, avec contrôle de son compte actif et dédoublonnage sans distinction de casse. Les deux parties voient alors leurs adresses respectives. Un dossier supprimé avant réservation disparaît de la file. Un compte destinataire bloqué ou une adresse invalide empêche l’envoi. Pendant une réservation SMTP, les changements d’adresse, blocages et suppressions R8 des deux comptes peuvent répondre 409. Après une modification R8 validée, la relance utilise les coordonnées à jour.

Le courriel UTF-8 comprend du texte et du HTML échappé, l’identité de l’étudiant, l’offre, l’entreprise, les dates prévues et la confirmation. Les dates absentes portent « À définir ». Le PDF joint est la version liée à la candidature, avec son nom sécurisé R9, son type application/pdf et ses octets vérifiés par taille et SHA-256. Une absence ou une altération empêche la soumission, sans substitution. Un échec SMTP n’affecte ni l’évaluation ni les téléchargements.

Le script H2 rejouable ajoute à candidatures les colonnes statut_envoi_convention (VARCHAR 16), date_envoi_convention, date_derniere_tentative_convention (TIMESTAMP), erreur_envoi_convention (VARCHAR 255), nombre_tentatives_convention (entier à 0), envoi_simule, resultat_incertain et envoi_reserve (booléens à false). Hibernate complète l’index idx_candidatures_envoi. Aucun historique détaillé par tentative. Les dossiers R6 à R9 restent sans demande, même avec PDF. Aucun rattachement ou envoi de rattrapage.

## CONTRAT API R10 DÉFINITIF

### Routes et authentification

Pour les trois routes de suivi, compte ADMIN actif et en-tête `Authorization: Bearer <jeton>` valide. Aucun corps de requête. Aucun destinataire, pièce jointe ou mode à transmettre. `id` désigne toujours l’identifiant numérique de la candidature.

| Méthode et chemin | Paramètres | Réponse |
|---|---|---|
| PUT `/api/admin/candidatures/{id}/confirmer` | id dans le chemin | 200, AdminCandidatureResponse. ACCEPTEE devient EN_COURS avec PDF courant valide, demande initiale automatique |
| GET `/api/admin/candidatures` | query facultative `statut` | 200, tableau de AdminCandidatureResponse, éventuellement vide |
| POST `/api/admin/conventions/{id}/relancer` | id dans le chemin | 202, AdminCandidatureResponse. La demande est acceptée, le transport reste à effectuer |

Le filtre GET porte sur le **stage**. Valeurs EN_ATTENTE, ACCEPTEE, REFUSEE, EN_COURS ou TERMINEE. Exemples `GET /api/admin/candidatures?statut=EN_COURS` et `GET /api/admin/candidatures?statut=TERMINEE`. Pour rechercher les échecs des deux catégories, lire la liste sans filtre et filtrer localement sur `statutEnvoiConvention === 'ECHEC'`. Aucune consultation individuelle supplémentaire.

Les routes R9 restent disponibles. ADMIN actif peut lire les métadonnées par GET et déposer par POST sur `/api/admin/convention-document` (multipart/form-data, champ fichier, PDF valide de 10 Mio maximum). GET `/api/admin/convention-document/telecharger` fournit le PDF courant à l’admin. GET `/api/candidatures/{id}/convention` fournit le PDF historique uniquement à l’étudiant titulaire et à l’entreprise propriétaire actifs, pour EN_COURS ou TERMINEE. Les GET sont sans corps. Les réponses PDF réussies sont en application/pdf, HTTP 200. L’échec d’envoi laisse le téléchargement accessible si le fichier est intact.

### Champs administratifs ajoutés

| Champ | Type et interprétation |
|---|---|
| statutEnvoiConvention | chaîne EN_ATTENTE, ENVOYE, ECHEC ou null, indépendante de statut |
| dateEnvoiConvention | date-heure nullable de l’acceptation SMTP enregistrée |
| dateDerniereTentativeConvention | date-heure nullable du début de la dernière tentative |
| nombreTentativesConvention | entier, 0 avant réservation, incrément à chaque prise en charge, y compris simulation ou échec de préparation |
| erreurEnvoiConvention | chaîne française contrôlée ou null, effacée à la relance |
| envoiSimule | booléen, true pour une demande LOG |
| resultatIncertain | booléen, true si la soumission a pu aboutir sans résultat fiable |

Les dates civiles restent au format YYYY-MM-DD. Les dates-heures sont locales au serveur en ISO 8601, sans suffixe Z, avec fractions possibles. Ne pas ajouter de décalage UTC. Pour TERMINEE, dateFinReelle et evaluation gardent le contrat R7. Exemple d’évaluation complète `{"id":9,"note":18,"commentaire":"Très bon travail","dateEvaluation":"2027-04-02T15:00:00"}`. Aucune information d’erreur SMTP dans les DTO étudiant et entreprise.

### Exemples complets du même dossier

**Confirmation, HTTP 200**

```json
{
  "id": 42,
  "dateCandidature": "2026-12-10T12:30:00",
  "statut": "EN_COURS",
  "offreId": 15,
  "offreTitre": "Développement Java",
  "nomEntreprise": "Entreprise Exemple",
  "etudiantId": 8,
  "etudiantNom": "Amrani",
  "etudiantPrenom": "Salma",
  "etudiantEmail": "salma@example.test",
  "etudiantFiliere": "Informatique",
  "dateDebut": "2027-01-02",
  "dateFin": "2027-04-02",
  "dateConfirmation": "2026-12-17T10:45:00",
  "dateFinReelle": null,
  "conventionAssociee": true,
  "places": 2,
  "placesAttribuees": 1,
  "placesRestantes": 1,
  "evaluation": null,
  "statutEnvoiConvention": "EN_ATTENTE",
  "dateEnvoiConvention": null,
  "dateDerniereTentativeConvention": null,
  "nombreTentativesConvention": 0,
  "erreurEnvoiConvention": null,
  "envoiSimule": false,
  "resultatIncertain": false
}
```

**GET après échec, HTTP 200**

```json
[
  {
    "id": 42,
    "dateCandidature": "2026-12-10T12:30:00",
    "statut": "EN_COURS",
    "offreId": 15,
    "offreTitre": "Développement Java",
    "nomEntreprise": "Entreprise Exemple",
    "etudiantId": 8,
    "etudiantNom": "Amrani",
    "etudiantPrenom": "Salma",
    "etudiantEmail": "salma@example.test",
    "etudiantFiliere": "Informatique",
    "dateDebut": "2027-01-02",
    "dateFin": "2027-04-02",
    "dateConfirmation": "2026-12-17T10:45:00",
    "dateFinReelle": null,
    "conventionAssociee": true,
    "places": 2,
    "placesAttribuees": 1,
    "placesRestantes": 1,
    "evaluation": null,
    "statutEnvoiConvention": "ECHEC",
    "dateEnvoiConvention": null,
    "dateDerniereTentativeConvention": "2026-12-17T10:45:01",
    "nombreTentativesConvention": 1,
    "erreurEnvoiConvention": "Authentification SMTP refusée. Vérifiez les paramètres de messagerie.",
    "envoiSimule": false,
    "resultatIncertain": false
  }
]
```

**Relance, HTTP 202**. Le compteur et l’heure précédents subsistent jusqu’à la nouvelle réservation.

```json
{
  "id": 42,
  "dateCandidature": "2026-12-10T12:30:00",
  "statut": "EN_COURS",
  "offreId": 15,
  "offreTitre": "Développement Java",
  "nomEntreprise": "Entreprise Exemple",
  "etudiantId": 8,
  "etudiantNom": "Amrani",
  "etudiantPrenom": "Salma",
  "etudiantEmail": "salma@example.test",
  "etudiantFiliere": "Informatique",
  "dateDebut": "2027-01-02",
  "dateFin": "2027-04-02",
  "dateConfirmation": "2026-12-17T10:45:00",
  "dateFinReelle": null,
  "conventionAssociee": true,
  "places": 2,
  "placesAttribuees": 1,
  "placesRestantes": 1,
  "evaluation": null,
  "statutEnvoiConvention": "EN_ATTENTE",
  "dateEnvoiConvention": null,
  "dateDerniereTentativeConvention": "2026-12-17T10:45:01",
  "nombreTentativesConvention": 1,
  "erreurEnvoiConvention": null,
  "envoiSimule": false,
  "resultatIncertain": false
}
```

**GET après acceptation SMTP, HTTP 200**

```json
[
  {
    "id": 42,
    "dateCandidature": "2026-12-10T12:30:00",
    "statut": "EN_COURS",
    "offreId": 15,
    "offreTitre": "Développement Java",
    "nomEntreprise": "Entreprise Exemple",
    "etudiantId": 8,
    "etudiantNom": "Amrani",
    "etudiantPrenom": "Salma",
    "etudiantEmail": "salma@example.test",
    "etudiantFiliere": "Informatique",
    "dateDebut": "2027-01-02",
    "dateFin": "2027-04-02",
    "dateConfirmation": "2026-12-17T10:45:00",
    "dateFinReelle": null,
    "conventionAssociee": true,
    "places": 2,
    "placesAttribuees": 1,
    "placesRestantes": 1,
    "evaluation": null,
    "statutEnvoiConvention": "ENVOYE",
    "dateEnvoiConvention": "2026-12-17T11:03:02",
    "dateDerniereTentativeConvention": "2026-12-17T11:03:01",
    "nombreTentativesConvention": 2,
    "erreurEnvoiConvention": null,
    "envoiSimule": false,
    "resultatIncertain": false
  }
]
```

**Simulation LOG terminée, exemple d’objet de liste**

```json
{
  "id": 42,
  "dateCandidature": "2026-12-10T12:30:00",
  "statut": "EN_COURS",
  "offreId": 15,
  "offreTitre": "Développement Java",
  "nomEntreprise": "Entreprise Exemple",
  "etudiantId": 8,
  "etudiantNom": "Amrani",
  "etudiantPrenom": "Salma",
  "etudiantEmail": "salma@example.test",
  "etudiantFiliere": "Informatique",
  "dateDebut": "2027-01-02",
  "dateFin": "2027-04-02",
  "dateConfirmation": "2026-12-17T10:45:00",
  "dateFinReelle": null,
  "conventionAssociee": true,
  "places": 2,
  "placesAttribuees": 1,
  "placesRestantes": 1,
  "evaluation": null,
  "statutEnvoiConvention": null,
  "dateEnvoiConvention": null,
  "dateDerniereTentativeConvention": "2026-12-17T10:45:01",
  "nombreTentativesConvention": 1,
  "erreurEnvoiConvention": null,
  "envoiSimule": true,
  "resultatIncertain": false
}
```

### Affichage et actions React

- EN_ATTENTE indique une demande enregistrée ou en cours. Si envoiSimule vaut true, afficher « Simulation en cours ». Désactiver la relance. Le PUT déclenche déjà la demande.
- ENVOYE signifie « Accepté par le serveur SMTP ». Aucune garantie de réception finale ou de lecture. Aucune relance.
- ECHEC indique qu’une intervention est requise. Afficher erreurEnvoiConvention en texte simple. Avec resultatIncertain=true, mettre en évidence le risque de doublon et demander une vérification auprès du fournisseur avant de confirmer la relance.
- null avec envoiSimule=true indique « Simulation terminée, aucun e-mail envoyé ». LOG valide le dossier, les destinataires et le PDF sans soumission. La date d’envoi reste nulle. Une simulation réussie ne sera jamais expédiée automatiquement au passage en SMTP.
- null avec envoiSimule=false indique « Aucun envoi enregistré ». Cela inclut les anciens stages R6 à R9. Aucun envoi ni relance implicite.
- Afficher **Relancer** uniquement pour ADMIN actif, statut EN_COURS ou TERMINEE, conventionAssociee=true et statutEnvoiConvention=ECHEC. Désactiver pendant le POST. Le serveur vérifie encore le fichier et refuse une relance réelle en mode LOG. Une simulation échouée peut être relancée avec le mode alors configuré. Les adresses sont relues sur les comptes liés. La copie entreprise dépend de STAGEFLOW_MAIL_CC_ENTREPRISE.
- À réception du PUT ou POST, intégrer le DTO puis relire le GET. Si le filtre ACCEPTEE masque un stage confirmé, passer à EN_COURS ou rafraîchir sans filtre. Tant que des demandes sont en attente, programmer le prochain GET deux secondes après la réponse, sans chevauchement. Arrêter après 30 lectures et proposer « Actualiser ». Annuler à la sortie de page ou au changement de filtre. Suspendre pour un onglet masqué, reprendre au retour. Une temporisation côté navigateur ne traduit aucun échec SMTP. Ne jamais répéter automatiquement le PUT ou le POST.

### Erreurs HTTP

| Code | Situation et conduite |
|---|---|
| 400 | Identifiant non numérique ou filtre invalide |
| 401 | JWT absent, expiré, révoqué, invalide ou compte bloqué. Revenir à l’authentification |
| 403 | Compte authentifié sans le rôle requis |
| 404 | Candidature inexistante ou PDF introuvable au téléchargement |
| 409 | Statut incompatible, double confirmation, document absent ou altéré à la confirmation ou relance, envoi déjà accepté ou en attente, absence d’échec, conflit concurrent ou SMTP à réactiver. Actualiser |
| 500 | Erreur interne pendant la requête. Relire le dossier avant toute autre action |

```json
{
  "status": 409,
  "error": "Conflit",
  "message": "Une tentative d’envoi est déjà en cours.",
  "fieldErrors": {}
}
```

Un échec asynchrone ne modifie pas rétroactivement le code HTTP. Il apparaît dans le GET. Le remplacement du PDF courant ne modifie pas la version utilisée pour le dossier.

### Fichiers frontend à adapter

Dans StageFlow FE, ajouter la fonction POST à `src/api/adminApi.js`, conserver getCandidaturesAdmin et confirmerStage. Étendre `src/api/responseGuards.js` pour les champs de suivi administratifs et `src/api/apiError.js` pour le 409. Gérer l’actualisation, les filtres, les états par identifiant et la relance dans `src/pages/AdminCandidaturesPage.jsx`. Afficher le détail du suivi dans `src/components/CandidatureDetails.jsx` uniquement dans le contexte admin. Aucune modification nécessaire dans les écrans de téléchargement étudiant ou entreprise.
