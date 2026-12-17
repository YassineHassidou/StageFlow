# StageFlow — Bilan backend R3 et contrat pour l’intégration frontend

**R3 « Motivation et identité de l’étudiant » est implémentée dans le backend Spring Boot.** La suite finale compte **50 tests réussis, 0 échec, 0 erreur et 0 test ignoré**. Les modifications locales R1/R2 ont été préservées.

**Point d’intégration frontend.** Le formulaire actuel envoie le CV seul. Le dépôt reçoit désormais un `400` tant que le frontend ne transmet pas `motivation`. La livraison R3 examinée porte sur le backend.

- Backend StageFlow — `C:/Users/LENOVO/Desktop/StageFlow`
- Frontend StageFlow FE — `C:/Users/LENOVO/Desktop/StageFlow FE`
- Projet Laravel de référence — `C:/Users/LENOVO/Downloads/stageflow-backend-main/stageflow-backend-main`

## 1. Fonctionnalités réalisées

- Le profil étudiant expose `cne`, `cni`, `diplomes`, `province`, `ville`, `dateNaissance` et `lieuNaissance`. CNE et CNI sont normalisés en majuscules après retrait des espaces extérieurs. Les contrôles d’unicité excluent le compte courant. Un conflit, y compris lors de requêtes concurrentes détectées par H2, renvoie `409` et les champs concernés dans `fieldErrors`.
- Le dépôt exige une motivation de 20 à 3 000 caractères après retrait des espaces extérieurs et une identité effective complète. Le multipart peut compléter ou modifier le profil. Une seule transaction enregistre le profil et la candidature. En cas d’annulation, le CV nouvellement créé est nettoyé et les fichiers déjà valides sont préservés.
- Le dépôt conserve les règles existantes d’accès, de disponibilité de l’offre, d’unicité étudiant-offre, de CV obligatoire et de statut initial `EN_ATTENTE`.
- L’étudiant consulte ses motivations. L’entreprise consulte les motivations et les `diplomes` du profil courant uniquement pour les candidatures à ses propres offres. Le `diplome` historique reste présent. Le CNE, la CNI, la naissance et les nouveaux champs de résidence restent réservés aux parcours autorisés et sont absents des réponses entreprise et d’offre.

## 2. Modifications de la base

Hibernate ajoute sept colonnes nullables à `etudiants` et la colonne nullable `motivation` à `candidatures`. Les contraintes `uk_etudiant_cne` et `uk_etudiant_cni` assurent l’unicité des deux identifiants séparément. Les anciennes lignes restent lisibles avec des valeurs `null` pour les données absentes. L’évolution a été testée depuis un schéma H2 synthétique R2 contenant déjà un profil et une candidature. Le fichier H2 réel n’a pas servi aux tests.

## 3. Fichiers créés et modifiés

| État | Couche | Fichiers |
|---|---|---|
| Créé | DTO et erreur | `src/main/java/com/stageflow/dto/IdentiteEtudiantRequest.java`, `src/main/java/com/stageflow/exception/ApiFieldException.java` |
| Créé | Intégration et données de test | `src/test/java/com/stageflow/controller/StageFlowR3IntegrationTest.java`, `src/test/resources/r3-schema-avant-migration.sql` |
| Modifié | Entités et repository | `Etudiant.java`, `Candidature.java`, `EtudiantRepository.java` |
| Modifié | DTO | `EtudiantProfilRequest.java`, `EtudiantProfilResponse.java`, `CandidatureResponse.java`, `CandidatureEtudiantResponse.java`, `CandidatureEntrepriseResponse.java` |
| Modifié | REST et services | `CandidatureController.java`, `ApiExceptionHandler.java`, `EtudiantProfilService.java`, `CandidatureService.java`, `CvStorageService.java` |
| Modifié | Tests unitaires | `CandidatureServiceTest.java`, `CvStorageServiceTest.java` |
| Modifié | Documentation et essais manuels | `docs/API-REPRISE.md`, `postman/StageFlow.postman_collection.json` |

## 4. Résultats des vérifications

| Exécution | Résultat |
|---|---|
| Avant modification | 27 tests réussis, dont les tests existants R1/R2. |
| Après la première implémentation | 48 tests réussis. |
| Ajout du schéma historique et des tests de nettoyage | 50 tests lancés, 1 échec causé par la lecture du script SQL avec l’encodage Windows. La lecture a été configurée en UTF-8. |
| Exécution finale de `.\mvnw.cmd test` | **50 tests réussis, 0 échec, 0 erreur, 0 ignoré**, dont 22 scénarios d’intégration R3. |

Le lancement Maven initial a échoué sur un verrou du cache local. Les suites ont été exécutées hors ligne avec un verrou Maven en mémoire. Les tests ont utilisé H2 en mémoire et un dossier de CV temporaire. La syntaxe JSON de la collection Postman a été vérifiée. Les requêtes de la collection n’ont pas été exécutées.

Les tests couvrent notamment les anciennes données, la conservation des champs, les conflits CNE/CNI, la concurrence, les bornes de motivation, l’identité incomplète, les accès par rôle et par propriétaire, les offres indisponibles, le dépôt en double et l’annulation de la transaction avec nettoyage du CV.

## 5. Décisions de contrat et intégration restante

Le libellé `error` du `400` est `Requête invalide`, conformément aux conventions du backend. `diplome` reste le champ historique de candidature. `diplomes` désigne le champ du profil courant et est ajouté à la lecture entreprise autorisée. L’ancien formulaire frontend doit être adapté au nouveau champ obligatoire `motivation`.

## 6. Message à transmettre à ChatGPT ou à Codex frontend

> Implémente le frontend de la phase R3 de StageFlow dans `C:/Users/LENOVO/Desktop/StageFlow FE`. Le backend Spring Boot R3 est déjà implémenté. Applique le contrat de la section suivante. La phase couvre la motivation et l’identité de l’étudiant. Préserve le design, les composants, les routes et les comportements R1/R2. Conserve le CV obligatoire. R4, R5 et R6 sont hors périmètre.
>
> Étends `EtudiantProfilPage.jsx` et `profilApi.js` avec les sept champs d’identité. Affiche les champs nullables des anciens profils correctement. Utilise le format `YYYY-MM-DD` pour la date de naissance et respecte la conservation des champs omis, nuls ou vides.
>
> Dans `OffreDetailPage.jsx`, préremplis l’identité depuis le profil, ajoute la motivation et conserve la sélection du CV. Dans `candidaturesApi.js`, construis un seul `FormData` avec le CV, la motivation et les champs d’identité à compléter ou à modifier. Laisse Axios et le navigateur générer la délimitation multipart. Le backend met à jour le profil lors du dépôt lui-même.
>
> Affiche les `fieldErrors` à côté des champs. Distingue un conflit CNE/CNI d’une candidature en double. Dans les listes de candidatures, gère `motivation: null` pour l’historique. Dans l’espace entreprise, distingue `diplomes` du profil et `diplome` de la candidature. Réutilise les tableaux, formulaires, styles, messages d’erreur et protections de routes existants. Vérifie le dépôt depuis un profil complet, le complément au dépôt, les conflits d’identité, l’ancien dossier et les cas R1/R2.

## 7. Contrat API final à joindre au prompt

## Phase R3 — Motivation et identité de l'étudiant

Utiliser `Authorization: Bearer <token>` pour toutes les routes de cette phase. Les réponses sont en JSON. Les champs de date de naissance sont au format `YYYY-MM-DD`. Les données R3 absentes des anciens dossiers sont renvoyées à `null`.

### `GET /api/etudiant/profil`

Rôle `ETUDIANT`. Retourne le profil du compte authentifié, sans paramètre ni corps. La réponse `200` contient `id`, `nom`, `prenom`, `email`, `telephone`, `filiere`, `niveau`, `cne`, `cni`, `diplomes`, `province`, `ville`, `dateNaissance` et `lieuNaissance`.

### `PUT /api/etudiant/profil`

Rôle `ETUDIANT`. Corps `application/json`. Les champs `nom` et `prenom` restent obligatoires. `telephone`, `filiere` et `niveau` gardent leur comportement existant. Les sept nouveaux champs sont facultatifs. Une valeur omise, `null`, vide ou composée d'espaces conserve la valeur enregistrée pour ces sept champs. Le rôle, l’identifiant et l’e-mail ne sont pas éditables sur cette route.

```json
{
  "nom": "Dupont",
  "prenom": "Camille",
  "telephone": "0600000000",
  "filiere": "Informatique",
  "niveau": "Master 1",
  "cne": " ex12345678 ",
  "cni": " ab123456 ",
  "diplomes": "Licence informatique",
  "province": "Rabat",
  "ville": "Rabat",
  "dateNaissance": "2002-03-04",
  "lieuNaissance": "Agadir"
}
```

La réponse `200` a la même structure que le GET. Dans cet exemple, `cne` vaut `EX12345678` et `cni` vaut `AB123456`. Les identifiants sont normalisés en supprimant les espaces extérieurs et en convertissant en majuscules. Chaque CNE et chaque CNI renseignés sont uniques dans leur colonne. Les valeurs absentes peuvent coexister et l'étudiant peut conserver ses propres identifiants. Date de naissance future ou invalide refusée. Limites après normalisation de 50 caractères pour `cne` et `cni`, 5 000 pour `diplomes` et 255 pour `nom`, `prenom`, `province`, `ville` et `lieuNaissance`.

### `POST /api/offres/{offreId}/candidatures`

Rôle `ETUDIANT`. Corps `multipart/form-data`. L’identité effective doit contenir les neuf champs énumérés ci-dessous. Envoyer uniquement les champs d’identité à compléter ou à corriger. Chaque champ omis, vide ou composé d'espaces reprend la valeur du profil. `diplome` est le champ historique de la candidature. `diplomes` est distinct et appartient au profil.

| Partie | Type | Règle |
|---|---|---|
| `cv` | Fichier | Obligatoire. PDF, DOC ou DOCX. Maximum 5 Mo pour le fichier et la requête multipart. |
| `motivation` | Texte | Obligatoire. Entre 20 et 3 000 caractères après suppression des espaces extérieurs. |
| `diplome` | Texte | Facultatif, valeur historique de la candidature. |
| `nom`, `prenom`, `cne`, `cni`, `diplomes`, `province`, `ville`, `lieuNaissance` | Texte | Parties facultatives. Chaque valeur effective est obligatoire après combinaison avec le profil. Les mêmes limites et normalisations que sur le profil s'appliquent. |
| `dateNaissance` | Texte ISO `YYYY-MM-DD` | Partie facultative. Date effective requise et non future. |

Exemple frontend avec profil déjà complet.

```js
const form = new FormData();
form.append("cv", fichierCv);
form.append("motivation", "Je souhaite approfondir mes compétences Java.");
form.append("ville", "Rabat"); // Facultatif, met à jour le profil pendant le dépôt
await axiosClient.post("/api/offres/" + offreId + "/candidatures", form);
```

Laisser le navigateur et Axios produire l’en-tête multipart et sa boundary. Le dépôt met à jour le profil et la candidature dans une transaction unique. Une annulation de transaction nettoie le fichier nouvellement créé. Les règles R1/R2 restent applicables, notamment une offre ouverte et visible, une date limite valide et une candidature par étudiant et par offre.

Réponse `201`. Le statut initial est `EN_ATTENTE`. Le DTO contient `id`, `dateCandidature`, `statut`, `cvNomOriginal`, `aCv`, `diplome`, `offreId`, `offreTitre`, `nomEntreprise`, `etudiantNom`, `etudiantPrenom`, `etudiantFiliere`, `etudiantEmail`, `etudiantTelephone` et `motivation`. Les réponses des routes existantes accepter/refuser utilisent également ce DTO.

### Lectures des candidatures

| Route | Accès | Réponse 200 |
|---|---|---|
| `GET /api/etudiant/candidatures` | `ETUDIANT`, uniquement ses candidatures | Tableau avec `id`, `dateCandidature`, `statut`, `offreId`, `offreTitre`, `nomEntreprise`, `cvNomOriginal`, `aCv`, `motivation`. |
| `GET /api/entreprise/candidatures` | `ENTREPRISE`, uniquement ses offres. Query `offreId` facultative. | Tableau avec `id`, `dateCandidature`, `statut`, `cvNomOriginal`, `aCv`, `diplome`, `offreId`, `offreTitre`, `etudiantNom`, `etudiantPrenom`, `etudiantFiliere`, `etudiantEmail`, `etudiantTelephone`, `motivation`, `diplomes`. |

`diplomes` en lecture entreprise reflète le profil étudiant courant. Les réponses entreprise et offre n'exposent pas le CNE, la CNI, la naissance ni les nouveaux champs de résidence. `motivation` est nulle pour les anciennes candidatures qui en sont dépourvues.

### Erreurs R3

| Statut | Cas |
|---|---|
| `400` | Profil, identité ou motivation invalide, CV obligatoire ou invalide, offre fermée, masquée ou expirée. Les erreurs d’identité ou de motivation utilisent les clés camelCase de `fieldErrors`. |
| `401` | Authentification requise ou session non valide selon les règles JWT existantes. |
| `403` | Rôle refusé ou filtrage des candidatures sur une offre appartenant à une autre entreprise. |
| `404` | Offre, étudiant ou ressource inexistante selon la route. |
| `409` | CNE ou CNI déjà utilisé, y compris si le conflit est détecté par H2. Les clés sont `cne` et/ou `cni`. Pour une candidature en double, le message R1 est conservé avec `fieldErrors` vide. |

Exemple de motivation trop courte.

```json
{
  "status": 400,
  "error": "Requête invalide",
  "message": "Les données sont invalides.",
  "fieldErrors": {
    "motivation": "La motivation doit contenir entre 20 et 3 000 caractères."
  }
}
```

Exemple de conflit CNI.

```json
{
  "status": 409,
  "error": "Conflit",
  "message": "Un identifiant est déjà utilisé.",
  "fieldErrors": {
    "cni": "Cette CNI est déjà utilisée."
  }
}
```
