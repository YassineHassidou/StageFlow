# StageFlow — Rapport backend R9

**Convention officielle de stage PDF** · 17 décembre 2026

## Bilan

La convention privée est désormais obligatoire à la confirmation d’une candidature acceptée. L’administrateur peut consulter sa disponibilité, la déposer, la remplacer et la télécharger. Chaque étudiant et chaque entreprise propriétaire récupère le PDF attribué à son stage, y compris après la fin du stage. Les anciens dossiers sans convention restent inchangés. Le contenu du PDF est conservé à l’identique.

## Vérifications effectuées

| Exécution Maven | Réussis | Échecs | Erreurs | Ignorés |
|---|---:|---:|---:|---:|
| Avant modification, R1 à R8 | 190 | 0 | 0 | 0 |
| Nouveaux tests R9 | 25 | 0 | 0 | 0 |
| Suite finale | 215 | 0 | 0 | 0 |

La commande `.\mvnw.cmd test` a terminé avec BUILD SUCCESS en 1 min 18 s. Les tests utilisent H2 en mémoire, des comptes fictifs et des répertoires temporaires. Les tests historiques de confirmation R6 et du parcours complet R7 déposent désormais un vrai PDF avant la transition. Leurs assertions sont conservées.

- Une version A est associée à deux stages. Après le dépôt de B, un nouveau stage reçoit B. La fin de stage et la suppression d’un autre dossier ne changent pas le fichier rattaché au premier.
- Une confirmation simultanée à un remplacement conserve une version complète, toujours téléchargeable après un troisième dépôt. L’annulation d’un remplacement supprime le nouveau fichier et conserve le précédent.
- Les tests couvrent notamment les refus d’accès, les documents vides, chiffrés, tronqués ou renommés, la corruption à taille constante, une référence hors du dossier autorisé et les limites multipart sur Tomcat réel.
- La migration a été rejouée sur une base synthétique avec des dossiers antérieurs. Aucun test sur la base H2 réelle.

## Modifications principales

Les fichiers Java de production se trouvent sous `src/main/java/com/stageflow/`.

| Domaine | Fichiers |
|---|---|
| Nouvelles entités | `entity/ConventionDocument.java`, `entity/ConventionCourante.java` |
| Nouvelle API | `controller/ConventionController.java`, `dto/ConventionDocumentResponse.java` |
| Nouveaux services et configuration | `service/ConventionService.java`, `service/ConventionStorageService.java`, `config/ConventionMultipartConfig.java` |
| Rattachement et confirmation | `entity/Candidature.java`, `service/AdminService.java` |
| Réponses enrichies | `AdminCandidatureResponse`, `CandidatureResponse`, `CandidatureEtudiantResponse`, `CandidatureEntrepriseResponse` dans `dto/` |
| Sécurité et erreurs | `config/SecurityConfig.java`, `exception/ApiExceptionHandler.java` |
| Dépendance et migration | `pom.xml`, `src/main/resources/schema.sql`, `src/main/resources/application.properties` |
| Tests | `ConventionTestPdf.java`, `StageFlowR9IntegrationTest.java`, `StageFlowR6IntegrationTest.java`, `StageFlowR7IntegrationTest.java` dans `src/test/java/com/stageflow/controller/` |
| Intégration | `docs/API-REPRISE.md`, `postman/StageFlow.postman_collection.json` |

## Points à vérifier au déploiement

Les 19 scénarios Postman R9 ont été contrôlés pour la syntaxe des scripts. Le Runner Postman et le frontend n’ont pas été exécutés. Prévoir un répertoire privé persistant accessible au processus de l’application, une sauvegarde cohérente des tables et des PDF et une capacité suffisante pour les anciennes versions. Si un proxy est utilisé, vérifier sa limite de requête afin de laisser passer l’enveloppe de 11 Mio.

Le message de spécification reçu s’arrête au début de l’exemple de réponse sans document. Les choix de routes de téléchargement, de champ multipart et de code de conflit sont explicités ci-dessous. Les projets de référence et le frontend n’ont pas été modifiés.

## R9 — Convention officielle de stage

La convention est un PDF commun fourni par l’établissement. Le serveur conserve ses octets sans personnalisation. Le remplacement change le PDF des **prochaines confirmations**. Chaque stage confirmé reste lié à sa propre version, y compris après son passage à `TERMINEE`.

### Routes et authentification

Toutes les opérations exigent un compte actif et l’en-tête `Authorization: Bearer <JWT>`. Le paramètre `{id}` désigne toujours une candidature. L’identifiant du document n’est jamais utilisé pour demander une ancienne version.

| Méthode et chemin | Accès | Succès |
|---|---|---|
| `GET /api/admin/convention-document` | ADMIN | 200, métadonnées ou état indisponible |
| `POST /api/admin/convention-document` | ADMIN | 200, métadonnées de la nouvelle version |
| `GET /api/admin/convention-document/telecharger` | ADMIN | 200, PDF officiel courant |
| `PUT /api/admin/candidatures/{id}/confirmer` | ADMIN | 200, réponse R6 enrichie, sans corps de requête |
| `GET /api/candidatures/{id}/convention` | ETUDIANT titulaire ou ENTREPRISE propriétaire de l’offre | 200, version liée au stage en cours ou terminé |

**État sans document lisible.** Une absence de dépôt, une suppression physique externe ou une empreinte non conforme rendent le document indisponible. Le GET des métadonnées renvoie toujours 200 pour un administrateur authentifié.

```json
{"disponible":false,"id":null,"nomOriginal":null,"taille":null,"dateDepot":null}
```

**État après dépôt.** La taille est exprimée en octets et la date locale est fixée par le serveur.

```json
{
  "disponible": true,
  "id": 3,
  "nomOriginal": "Convention_Stage_2026.pdf",
  "taille": 245760,
  "dateDepot": "2026-12-17T10:30:00"
}
```

### Dépôt et remplacement

Envoyer un `FormData` contenant le champ binaire `fichier`. Laisser le navigateur construire l’en-tête `multipart/form-data` et sa frontière. Le premier dépôt et les remplacements utilisent le même POST. Un dépôt refusé ne désactive pas le PDF précédent.

| Route POST | Fichier | Taille maximale du fichier | Requête multipart complète |
|---|---|---:|---:|
| `/api/admin/convention-document` | fichier, PDF | 10 485 760 octets (10 Mio) | 11 534 336 octets (11 Mio) |
| `/api/etudiant/profil/cv` | cv | 5 242 880 octets (5 Mio) | 6 291 456 octets (6 Mio) |
| `/api/offres/{offreId}/candidatures` | cv éventuel | 5 242 880 octets (5 Mio) | 6 291 456 octets (6 Mio) |

Les limites Tomcat du dépôt sont isolées par un enregistrement Servlet dédié, avec le même contexte Spring MVC et les mêmes filtres de sécurité. Le dispatcher principal et les validations de CV restent à 5/6 Mio. Les limites de l’enveloppe incluent toutes les parties et leurs en-têtes.

Le PDF doit être non vide, nommé avec une extension .pdf sans distinction de casse, et son nom nettoyé doit tenir en 255 caractères. Les chemins et caractères dangereux sont écartés. Le MIME déclaré peut être `application/pdf`, absent ou `application/octet-stream`. Le serveur contrôle la signature et utilise [Apache PDFBox 3.0.8](https://pdfbox.apache.org/download.html) en mode strict pour analyser la structure, refuser les documents chiffrés et vérifier la présence de pages. La validation des CV par signature seule ne suffisait pas pour cette obligation. Ce contrôle ne garantit ni la conformité du texte, ni une signature numérique, ni l’absence de contenu actif.

### Confirmation et consultation des stages

La règle R9 remplace l’ancienne possibilité R6 de confirmer sans PDF. L’administrateur confirme une candidature `ACCEPTEE` via le PUT existant. Sans PDF courant lisible et intact, la transaction échoue sans modifier le statut, la date ou la relation. En cas de succès, le serveur associe la version courante et renseigne `dateConfirmation` en passant à `EN_COURS`. Les dates de l’offre et le nombre de places sont conservés.

Les réponses de candidature générales, étudiant, entreprise et administrateur ajoutent le booléen `conventionAssociee`. Il signifie qu’une version est liée au dossier. La disponibilité physique est contrôlée au téléchargement. Exemple de réponse de confirmation avec des données fictives.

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
  "evaluation": null
}
```

Les listes existantes `GET /api/admin/candidatures?statut=ACCEPTEE`, `GET /api/etudiant/candidatures` et `GET /api/entreprise/candidatures` restent utilisables. Pour les étudiants et entreprises, afficher le téléchargement si `conventionAssociee === true` et si le statut est `EN_COURS` ou `TERMINEE`. Les anciennes candidatures restent sans association. Une version manquante ne doit jamais être remplacée silencieusement par le PDF courant.

Les téléchargements répondent avec `Content-Type: application/pdf`, `Content-Disposition: attachment` avec le nom d’origine sécurisé, `Content-Length` et `Cache-Control: no-store`. Avec Axios utiliser `responseType: 'blob'`, convertir les erreurs JSON éventuellement reçues en Blob, puis libérer l’URL temporaire du navigateur. Aucun chemin, nom de stockage, hash ou lien public n’est exposé.

### Erreurs

| HTTP | Situation |
|---|---|
| 400 | Champ fichier absent ou vide, mauvais nom, format invalide, document chiffré, dépassement de limite. Consulter `fieldErrors.fichier` |
| 401 | JWT absent, expiré, révoqué ou compte bloqué |
| 403 | Rôle non autorisé ou dossier d’un tiers |
| 404 | Téléchargement sans version lisible, stage non confirmé ou candidature absente |
| 409 | Confirmation sans convention valide, statut incompatible, seconde confirmation ou conflit de verrouillage |
| 415 | Dépôt hors multipart |
| 500 | Impossible d’enregistrer le document dans le stockage privé |

```json
{"status":400,"error":"Requête invalide","message":"La convention ne doit pas dépasser 10 Mio.","fieldErrors":{"fichier":"La convention ne doit pas dépasser 10 Mio."}}
```

```json
{"status":409,"error":"Conflit","message":"Déposez une convention officielle valide avant de confirmer le stage.","fieldErrors":{}}
```

### Migration, sécurité et R10

La table `convention_documents` contient les versions immuables. La ligne unique de `convention_courante` référence la version officielle, initialement nulle. Son verrou sérialise remplacement et association. La colonne nullable `candidatures.convention_document_id` référence la version de chaque stage en ManyToOne, sans cascade de suppression. Le script H2 est rejouable et Hibernate complète les tables et clés étrangères. Aucun rattachement rétroactif.

Le dossier privé `${app.upload-dir}/conventions` est distinct des CV. Chaque fichier est créé avec un UUID et une extension .pdf. Une annulation transactionnelle nettoie le nouveau fichier. Le serveur contrôle la taille et l’empreinte SHA-256 avant chaque utilisation. Les anciennes versions, même sans référence, sont conservées. Prévoir la capacité disque et sauvegarder ensemble base et stockage. Il n’existe aucune route d’historique ou de suppression des PDF.

La référence Laravel utilise un document partagé avec la clé 1, le disque local privé et la limite `max:10240`. Elle efface l’ancien fichier après remplacement et sert à l’entreprise le document courant. Elle expose l’envoi de la convention à l’étudiant par courriel, sans route de téléchargement étudiant équivalente dans les routes consultées. StageFlow autorise directement les deux parties concernées et conserve la version confirmée. La référence utilise 422 en l’absence de document à la confirmation. StageFlow utilise 409 selon les conventions de transition R6. En R10, le futur traitement devra relire la candidature et son document associé, jamais la sélection courante. Aucun e-mail, envoi en file ou mécanisme de relance en R9.

### Scénarios Postman

Le dossier R9 nécessite deux candidatures acceptées de deux étudiants chez la même entreprise, deux PDF différents, un faux PDF et quatre JWT de test fournis localement. Variables `r9StageA`, `r9StageB`, `r9TokenAdmin`, `r9TokenEtudiantA`, `r9TokenEtudiantB` et `r9TokenEntreprise`. Utiliser une instance de test. Sélectionner les fichiers localement, vérifier les réponses et comparer les téléchargements aux deux originaux.
