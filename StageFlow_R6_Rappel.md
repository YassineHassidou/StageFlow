# StageFlow — Rappel de réalisation R6

Document de passation récapitulant l’implémentation backend de la phase R6, ses vérifications et le contrat à utiliser pour l’intégration frontend.

## 1. Contexte et périmètre

- **Phase :** R6 — Cycle de stage, contrôle des places et confirmation administrative.
- **Dépôt modifié :** backend Spring Boot StageFlow.
- **Référence fonctionnelle consultée :** backend Laravel et frontend React de l’application de référence.
- **Frontend StageFlow :** non modifié.
- **Projet de référence :** non modifié.
- **Git :** aucun reset, commit ou push effectué.
- **Données :** aucune base réelle réinitialisée ou supprimée.

R6 n’implémente pas les évaluations de R7, la gestion administrative enrichie de R8, les conventions PDF de R9 ni les e-mails de R10.

## 2. Rappel des tâches réalisées

### Analyse et compatibilité

- [x] Consulté la feuille de route, la documentation API, les entités, services, repositories, contrôleurs, DTO, tests, configuration de sécurité et collection Postman accessibles.
- [x] Vérifié les changements locaux et préservé les modifications R1 à R5 déjà présentes.
- [x] Analysé le flux candidature/acceptation/confirmation dans le projet Laravel.
- [x] Confirmé l’incohérence de référence : l’acceptation entreprise passe directement à `EN_COURS`, alors que la confirmation administrative attend `ACCEPTEE`.
- [x] Suivi la séquence StageFlow de la roadmap : `EN_ATTENTE → ACCEPTEE → EN_COURS`.
- [x] Conservé le refus entreprise comme transition `EN_ATTENTE → REFUSEE`.

### Cycle de vie des candidatures

- [x] Étendu l’enum avec `EN_COURS` et `TERMINEE`, tout en conservant `EN_ATTENTE`, `ACCEPTEE` et `REFUSEE`.
- [x] Gardé la persistance sous forme chaîne (`EnumType.STRING`).
- [x] Autorisé côté entreprise uniquement l’acceptation ou le refus d’une candidature en attente.
- [x] Ajouté la confirmation administrative `ACCEPTEE → EN_COURS`.
- [x] Enregistré l’horodatage nullable `dateConfirmation` au moment de la confirmation.
- [x] N’ajouté aucune action R6 permettant de terminer un stage ou de confirmer deux fois.
- [x] Conservé l’acceptation administrative possible après clôture de l’offre si la candidature était déjà acceptée.

### Capacité et concurrence

- [x] Calculé les places attribuées depuis les statuts `ACCEPTEE`, `EN_COURS` et `TERMINEE`.
- [x] Exclu `EN_ATTENTE` et `REFUSEE` du calcul.
- [x] Calculé `placesRestantes = max(0, places - placesAttribuees)`.
- [x] Conservé la capacité historique par défaut à une place lorsque `places` est nul.
- [x] Bloqué les acceptations lorsque l’offre est fermée ou complète.
- [x] Autorisé le refus d’une candidature en attente même si l’offre est fermée.
- [x] Bloqué la réduction de capacité sous le nombre de places déjà attribuées, sans supprimer ou rétrograder les candidatures.
- [x] Ajouté des verrous transactionnels sur l’offre, puis la candidature, afin de sérialiser les mutations concurrentes.
- [x] Relu l’état des entités après acquisition des verrous pour éviter les décisions basées sur un état Hibernate périmé.
- [x] Ajouté des tests de concurrence couvrant notamment la dernière place, l’acceptation/refus simultanés, les confirmations répétées, la réduction de capacité et la clôture concurrente.

### API, droits et informations exposées

- [x] Conservé `PUT /api/candidatures/{id}/accepter` et `PUT /api/candidatures/{id}/refuser`.
- [x] Ajouté `PUT /api/admin/candidatures/{id}/confirmer`.
- [x] Ajouté `GET /api/admin/candidatures` avec filtre optionnel `statut`.
- [x] Ajouté le filtre optionnel `statut` aux listes étudiant et entreprise.
- [x] Conservé le filtre `offreId` entreprise et permis de le combiner avec `statut`.
- [x] Vérifié rôle, compte actif et propriété des offres pour les actions concernées.
- [x] Ajouté un DTO administratif dédié sans chemin de stockage CV ni données inutiles.
- [x] Étendu les DTO nécessaires avec les dates de stage et/ou les compteurs de capacité.
- [x] Conservé les propriétés R1–R5 pertinentes, notamment motivation et métadonnées CV autorisées.
- [x] Maintenu la séparation entre une offre masquée et une offre fermée.
- [x] Conservé les règles existantes concernant les dates limites de candidature.
- [x] N’automatisé ni la fermeture des offres complètes ni la fin d’un stage à sa date prévue.

### Base de données et documentation

- [x] Ajouté `date_confirmation` comme champ nullable.
- [x] Ajouté une migration H2 de la colonne `candidatures.statut` de l’ancien ENUM vers `VARCHAR(32)`.
- [x] Vérifié la migration sur un schéma H2 synthétique contenant les anciens statuts.
- [x] Conservé les statuts historiques, sans conversion automatique d’`ACCEPTEE` vers `EN_COURS`.
- [x] Complété `docs/API-REPRISE.md` avec le contrat R6.
- [x] Ajouté un groupe de 11 requêtes R6 dans la collection Postman.
- [x] Vérifié que le JSON Postman est lisible et valide.
- [x] Vérifié l’absence de BOM dans les nouveaux fichiers de migration, documentation R6 et collection Postman.

## 3. Fichiers R6

### Créés

- `src/main/java/com/stageflow/dto/AdminCandidatureResponse.java`
- `src/main/java/com/stageflow/repository/OffreStatistiquesProjection.java`
- `src/main/resources/schema.sql`
- `src/test/java/com/stageflow/controller/StageFlowR6IntegrationTest.java`
- `StageFlow_R6_Rappel.md` (ce document)

### Modifiés

- `src/main/java/com/stageflow/entity/StatutCandidature.java`
- `src/main/java/com/stageflow/entity/Candidature.java`
- `src/main/java/com/stageflow/repository/CandidatureRepository.java`
- `src/main/java/com/stageflow/repository/OffreRepository.java`
- `src/main/java/com/stageflow/service/CandidatureService.java`
- `src/main/java/com/stageflow/service/OffreService.java`
- `src/main/java/com/stageflow/service/AdminService.java`
- `src/main/java/com/stageflow/controller/CandidatureController.java`
- `src/main/java/com/stageflow/controller/OffreController.java`
- `src/main/java/com/stageflow/controller/AdminController.java`
- `src/main/java/com/stageflow/dto/CandidatureResponse.java`
- `src/main/java/com/stageflow/dto/CandidatureEtudiantResponse.java`
- `src/main/java/com/stageflow/dto/CandidatureEntrepriseResponse.java`
- `src/main/java/com/stageflow/dto/OffreResponse.java`
- `src/main/java/com/stageflow/dto/EntrepriseOffreResponse.java`
- `src/main/java/com/stageflow/dto/AdminOffreResponse.java`
- `src/test/java/com/stageflow/service/CandidatureServiceTest.java`
- `src/test/java/com/stageflow/service/OffreServiceTest.java`
- `docs/API-REPRISE.md`
- `postman/StageFlow.postman_collection.json`

Le dépôt contenait déjà des modifications locales d’autres phases. La liste ci-dessus identifie les fichiers concernés par R6 ; elle ne signifie pas que les autres changements locaux ont été annulés ou remplacés.

## 4. Tests réalisés

Commande exécutée :

```powershell
.\mvnw.cmd test
```

Résultat final :

```text
Tests run: 99, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

Le test d’intégration R6 contient 15 tests, tous réussis. La suite inclut des tests utilisant des bases H2 en mémoire et un répertoire temporaire. Les scénarios de concurrence testés ont donné le résultat attendu : pas de dépassement de capacité ni de transition double.

## 5. Contrat API R6 définitif

### Statuts

```text
EN_ATTENTE
ACCEPTEE
REFUSEE
EN_COURS
TERMINEE
```

Transitions R6 disponibles :

```text
Entreprise propriétaire : EN_ATTENTE -> ACCEPTEE
Entreprise propriétaire : EN_ATTENTE -> REFUSEE
Administrateur actif     : ACCEPTEE -> EN_COURS
```

`EN_COURS → TERMINEE` n’est pas exposé en R6. Il sera associé au processus d’évaluation de R7.

### Actions entreprise

```http
PUT /api/candidatures/{id}/accepter
Authorization: Bearer <JWT_ENTREPRISE>
```

Corps : aucun. Rôle `ENTREPRISE`, propriétaire de l’offre et compte actif. La candidature doit être `EN_ATTENTE`, l’offre ouverte et une place disponible. Succès `200` avec le DTO candidature. Capacité atteinte, offre fermée ou transition impossible : `409`.

```http
PUT /api/candidatures/{id}/refuser
Authorization: Bearer <JWT_ENTREPRISE>
```

Corps : aucun. Même contrôle de rôle et de propriété. La candidature doit être `EN_ATTENTE`. Le refus reste possible si l’offre est fermée. Succès `200` avec le DTO candidature.

Réponse candidature :

```json
{
  "id": 15,
  "dateCandidature": "2026-12-16T12:00:00",
  "statut": "ACCEPTEE",
  "cvNomOriginal": "CV_Camille.pdf",
  "aCv": true,
  "diplome": "Licence",
  "offreId": 8,
  "offreTitre": "Développeur Java Spring Boot",
  "nomEntreprise": "Entreprise Exemple",
  "etudiantNom": "Dupont",
  "etudiantPrenom": "Camille",
  "etudiantFiliere": "Informatique",
  "etudiantEmail": "camille@example.com",
  "etudiantTelephone": "0600000000",
  "motivation": "Je souhaite rejoindre votre équipe pour approfondir mes compétences.",
  "sourceCv": "PROFIL",
  "dateDebut": "2027-01-01",
  "dateFin": "2027-06-30",
  "dateConfirmation": null,
  "places": 3,
  "placesAttribuees": 1,
  "placesRestantes": 2
}
```

Les propriétés R1–R5 sont conservées. `sourceCv` peut valoir `PROFIL`, `CANDIDATURE` ou `null` selon le dossier.

### Confirmation administrative

```http
PUT /api/admin/candidatures/{id}/confirmer
Authorization: Bearer <JWT_ADMIN>
```

Corps : aucun. Réservé à `ADMIN` actif. Seul un dossier `ACCEPTEE` peut être confirmé. Succès `200` avec `AdminCandidatureResponse`. R6 n’exige pas de PDF de convention.

Exemple de réponse :

```json
{
  "id": 15,
  "dateCandidature": "2026-12-16T12:00:00",
  "statut": "EN_COURS",
  "offreId": 8,
  "offreTitre": "Développeur Java Spring Boot",
  "nomEntreprise": "Entreprise Exemple",
  "etudiantId": 12,
  "etudiantNom": "Dupont",
  "etudiantPrenom": "Camille",
  "etudiantEmail": "camille@example.com",
  "etudiantFiliere": "Informatique",
  "dateDebut": "2027-01-01",
  "dateFin": "2027-06-30",
  "dateConfirmation": "2026-12-16T12:30:00",
  "places": 3,
  "placesAttribuees": 1,
  "placesRestantes": 2
}
```

### Consultation et filtres

```http
GET /api/admin/candidatures?statut=ACCEPTEE
GET /api/admin/candidatures?statut=EN_COURS
GET /api/admin/candidatures?statut=TERMINEE
```

Rôle `ADMIN` actif. `statut` est facultatif. La réponse est un tableau de `AdminCandidatureResponse`.

```http
GET /api/etudiant/candidatures?statut=EN_COURS
```

Rôle `ETUDIANT`. Retourne uniquement les candidatures de l’étudiant connecté. Sans filtre, le comportement antérieur est conservé.

```http
GET /api/entreprise/candidatures?offreId=8&statut=EN_COURS
```

Rôle `ENTREPRISE`. `offreId` et `statut` sont facultatifs et combinables. Seules les candidatures des offres de l’entreprise authentifiée sont retournées.

Les filtres acceptent les cinq statuts, après suppression des espaces extérieurs et sans sensibilité à la casse. Une valeur inconnue retourne `400`.

### Champs de capacité

Les DTO d’offres, les réponses entreprise/admin qui les utilisent et les réponses candidature concernées fournissent :

- `places` : capacité effective de l’offre ;
- `placesAttribuees` : nombre de candidatures en `ACCEPTEE`, `EN_COURS` ou `TERMINEE` ;
- `placesRestantes` : `max(0, places - placesAttribuees)`.

Les réponses `GET /api/etudiant/candidatures` conservent leurs propriétés de candidature et dates de stage ; les compteurs sont fournis dans les DTO prévus pour les offres, l’entreprise, l’administration et les réponses de mutation.

### Erreurs

Enveloppe :

```json
{
  "status": 409,
  "error": "Conflit",
  "message": "Toutes les places de cette offre sont déjà attribuées.",
  "fieldErrors": {}
}
```

- `400` : valeur du filtre invalide ;
- `401` : session absente/invalide ou compte bloqué selon les règles existantes ;
- `403` : rôle interdit ou entreprise non propriétaire ;
- `404` : offre ou candidature inexistante ;
- `409` : capacité atteinte, offre clôturée lors d’une acceptation, transition interdite, confirmation répétée ou réduction de capacité sous les places attribuées.

Lors d’une réduction de capacité interdite, `fieldErrors.places` contient le nombre déjà attribué. Les messages métier sont en français.

## 6. Prérequis pour R7

- Conserver le nouveau statut `EN_COURS` comme état d’un stage confirmé.
- Définir la transition vers `TERMINEE` dans le parcours d’évaluation.
- Ajouter les champs et validations d’évaluation sans autoriser la fin du stage par une route générique.
- Maintenir la consommation d’une place par les candidatures `TERMINEE`.
- Ne pas modifier les règles R6 de capacité ni la propriété des dossiers.

## 7. Points à retenir

- Le backend R6 est implémenté ; le frontend StageFlow reste à intégrer.
- La convention PDF reste hors R6 et sera traitée en R9.
- Les e-mails restent hors R6 et seront traités en R10.
- La stratégie de référence présente une incohérence d’état ; StageFlow suit la séquence documentée dans sa roadmap.
- Aucun résultat de test n’est revendiqué sans exécution : le résultat ci-dessus provient de la commande complète réellement exécutée.
