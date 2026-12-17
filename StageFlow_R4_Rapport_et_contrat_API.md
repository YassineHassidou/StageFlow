# StageFlow — Rapport R4 et contrat API pour ChatGPT

**R4 « Gestion du CV dans le profil étudiant » est implémentée dans le backend Spring Boot.** La suite finale passe avec **78 tests réussis, 0 échec, 0 erreur et 0 test ignoré**. Les modifications locales R1 à R3 et la base H2 réelle ont été préservées. Le frontend est à intégrer.

- Backend StageFlow — `C:/Users/LENOVO/Desktop/StageFlow`
- Frontend StageFlow FE — `C:/Users/LENOVO/Desktop/StageFlow FE`
- Backend de référence — `C:/Users/LENOVO/Downloads/stageflow-backend-main/stageflow-backend-main`
- Frontend de référence — `C:/Users/LENOVO/Downloads/stageflow--main/stageflow--main`

## 1. Fonctionnalités réalisées

Un étudiant actif peut déposer un premier CV, consulter sa présence et son nom original, le télécharger et le remplacer. Le CV est facultatif, privé et persiste entre les sessions. Le profil conserve tous les champs de R3 et expose désormais `aCvProfil` et `cvProfilNomOriginal` dans les réponses GET et PUT.

Un seul CV de profil est actif à la fois. Le fichier de candidature demeure obligatoire, indépendant et soumis au contrat R3. Le dépôt et le remplacement du CV de profil passent par la même route. Le changement des informations personnelles du profil préserve son CV.

## 2. Fichiers créés et modifiés

| État | Couche | Fichiers |
|---|---|---|
| Créé | Tests d’intégration | `src/test/java/com/stageflow/controller/EtudiantCvProfilIntegrationTest.java` |
| Modifiés | Modèle et API | `Etudiant.java`, `EtudiantProfilResponse.java`, `EtudiantProfilController.java`, `SecurityConfig.java`, `ApiExceptionHandler.java` |
| Modifiés | Persistance et stockage | `EtudiantRepository.java`, `CandidatureRepository.java`, `EtudiantProfilService.java`, `CvStorageService.java`, `AdminService.java`, `src/main/resources/application.properties` |
| Modifiés | Tests unitaires | `AdminServiceTest.java`, `CvStorageServiceTest.java` |
| Modifiés | Documentation | `docs/API-REPRISE.md`, `postman/StageFlow.postman_collection.json` |

La collection Postman contient huit scénarios R4. Ils couvrent le profil sans CV et avec CV, le premier dépôt, le remplacement, le téléchargement, le fichier invalide, l’accès anonyme et l’accès entreprise.

## 3. Base de données, stockage et cycle de vie

Hibernate ajoute deux colonnes nullables dans `etudiants`, `cv_profil_fichier` et `cv_profil_nom_original`. Le fichier reste sur disque, et le type de réponse est déduit de l’extension validée. La migration a été vérifiée sur un schéma H2 synthétique contenant des données historiques. La base réelle n’a pas servi aux tests.

`CvStorageService` réutilise la validation du nom, du contenu et de la taille. Le dossier privé par défaut est `./uploads/cv-profil`, distinct de `./uploads/cv` pour les candidatures. Chaque fichier reçoit une référence technique unique. Le nom original sécurisé est le seul nom exposé dans les réponses.

Le remplacement verrouille la ligne de l’étudiant, écrit le nouveau fichier et met à jour les métadonnées. Après commit, l’ancien fichier est supprimé. Si l’opération est annulée, le nouveau fichier est nettoyé et l’ancien est conservé. Un test avec deux remplacements concurrents vérifie que la référence finale reste téléchargeable.

Le JWT détermine le propriétaire. Entreprises et administrateurs n’ont pas accès aux routes réservées à l’étudiant. Le blocage du compte conserve le CV. Sa suppression effective programme le nettoyage du fichier après commit. Pour éviter un problème Hibernate lors de la suppression d’un étudiant ayant des candidatures, le service lit leurs références de fichiers par projection avant leur effacement SQL.

## 4. Tests et vérifications

| Exécution | Résultat |
|---|---|
| Avant R4 | 50 tests réussis, 0 échec, 0 erreur, 0 ignoré |
| Première suite R4 | 76 tests exécutés, 0 échec d’assertion, 1 erreur Hibernate à la suppression d’un étudiant ayant des candidatures, 0 ignoré |
| Après correction de la suppression | 77 tests réussis, 0 échec, 0 erreur, 0 ignoré |
| Suite finale `.\mvnw.cmd test` | **78 tests réussis, 0 échec, 0 erreur et 0 ignoré**, dont 26 scénarios d’intégration R4 et 2 nouveaux tests unitaires |

Les tests utilisent H2 en mémoire et un répertoire temporaire. Maven a été exécuté hors ligne avec un verrou de cache en mémoire. Les essais HTTP sur Tomcat ont accepté un fichier de 5 242 880 octets avec son enveloppe multipart et rejeté un fichier de 5 242 881 octets. La suite vérifie les remplacements concurrents, la conservation de l’ancien CV lors d’un rollback ou d’un échec de mise à jour en H2, le nettoyage après suppression et l’isolation entre étudiants et candidatures.

La collection Postman a été vérifiée comme JSON et les fichiers ont été vérifiés en UTF-8 sans BOM. Les requêtes Postman et l’intégration navigateur restent à exécuter. Si un proxy est utilisé au déploiement, vérifier sa limite de taille de requête.

## 5. Comparaison avec le projet de référence

| Point | Projet Laravel de l’ami | StageFlow R4 |
|---|---|---|
| Dépôt | PDF jusqu’à 10 Mo, champ multipart `cv` | PDF, DOC ou DOCX jusqu’à 5 Mo, champ `cv` |
| Métadonnées | `cv_path` sert d’indicateur de présence | `aCvProfil` et `cvProfilNomOriginal`, sans référence technique |
| Téléchargement | Nom fixe `mon-cv.pdf` | Nom original sécurisé et type correspondant au format |
| Remplacement | Écriture du nouveau chemin puis suppression de l’ancien fichier | Verrou du profil, nettoyage de l’ancien fichier après commit et du nouveau après rollback |
| Suppression du compte | Suppression logique, sans nettoyage explicite du CV dans le contrôleur | Suppression physique existante, nettoyage après succès |
| Formulaire | Enregistrement du profil, puis dépôt du CV si sélectionné | PUT profil et POST fichier distincts. Le POST renvoie le profil complet actualisé. |
| Candidature | Téléchargement entreprise avec repli possible sur le CV de profil | CV de candidature obligatoire et indépendant. Repli réservé à R5. |

## 6. Instructions à transmettre à ChatGPT ou à Codex frontend

> Intègre la phase R4 dans `C:/Users/LENOVO/Desktop/StageFlow FE`. Le backend est implémenté et son contrat figure dans la section suivante. Travaille dans le profil étudiant et préserve les composants, styles, validations et parcours R1 à R3.
>
> Étends `normalizeProfile` dans `src/api/profilApi.js` pour conserver `aCvProfil` et `cvProfilNomOriginal`. Ajoute le POST multipart et le GET binaire avec `axiosClient`. Dans `EtudiantProfilPage.jsx`, affiche l’état sans CV ou le nom du CV et les actions Déposer, Remplacer et Télécharger. Utilise le profil complet renvoyé par le POST pour actualiser l’affichage. Après un échec de remplacement, laisse visible l’état de l’ancien CV.
>
> Affiche `fieldErrors.cv` près du champ fichier. Pour un téléchargement, lis `Content-Disposition`, en privilégiant `filename*` et en utilisant `cvProfilNomOriginal` en secours. Avec `responseType: "blob"`, décoder aussi les erreurs JSON reçues sous forme de Blob. Révoque l’URL d’objet après le téléchargement. Garde les boutons de dépôt et de remplacement indisponibles pendant l’envoi. Vérifie le GET profil après un dépôt et après un PUT des données personnelles.
>
> Le formulaire et le téléchargement du CV de candidature restent sous le contrat R3. La réutilisation du CV de profil par une candidature relève de R5.

## 7. Prérequis pour R5

Le stockage privé et les références séparées sont prêts. Avant R5, décider si la candidature conserve le CV de profil tel qu’il était au dépôt ou résout le CV courant au téléchargement. Cela déterminera le traitement des références lors d’un remplacement et les tests d’accès pour l’entreprise propriétaire de l’offre. Le dépôt de candidature exige toujours son fichier en R4.

## 8. Contrat API définitif R4

## Phase R4 — Gestion du CV dans le profil étudiant

Tous les endpoints de cette section nécessitent `Authorization: Bearer <token>` et le rôle `ETUDIANT`. Le propriétaire est le compte actif identifié par le JWT. Un identifiant fourni dans la requête ne sélectionne jamais un autre profil. Le CV de profil est facultatif, persiste entre les sessions et est distinct des fichiers de candidature.

### `GET /api/etudiant/profil` et `PUT /api/etudiant/profil`

Les champs de profil R3 sont conservés. Les réponses `200` ajoutent `aCvProfil` (booléen) et `cvProfilNomOriginal` (nom de fichier affichable, nullable). `aCvProfil` indique que le profil possède des métadonnées de CV. Si les métadonnées existent et que le fichier a disparu du disque, le téléchargement renvoie `404` et un nouveau dépôt permet de le remplacer.

Exemple partiel sans CV.

```json
{
  "id": 12,
  "nom": "Dupont",
  "prenom": "Camille",
  "aCvProfil": false,
  "cvProfilNomOriginal": null
}
```

Les champs R4 sont en lecture seule dans le JSON du profil. Un `PUT` sur le profil n’écrit aucun fichier. La réponse contient toujours les métadonnées courantes, même quand les valeurs de CV éventuellement fournies par le client sont ignorées.

### `POST /api/etudiant/profil/cv`

Corps `multipart/form-data` avec la partie fichier obligatoire `cv`. Formats PDF (`.pdf`), DOC (`.doc`) et DOCX (`.docx`). Limite de **5 Mo par fichier (5 242 880 octets)** et **6 Mo pour la requête multipart (6 291 456 octets)**. L’extension, les signatures de contenu et, pour DOCX, la présence de `word/document.xml` sont vérifiées. Un fichier vide est refusé. Les caractères de contrôle du nom sont remplacés, les segments de chemin supprimés et le nom affichable limité à 255 caractères.

La même route sert au premier dépôt et au remplacement. La réponse `200` est le profil complet, avec tous ses champs R3 et `aCvProfil: true`, `cvProfilNomOriginal: "CV_Camille.pdf"` dans cet exemple.

```js
const form = new FormData();
form.append("cv", fichierCv);
const { data: profil } = await axiosClient.post("/api/etudiant/profil/cv", form);
```

Laisser Axios et le navigateur générer l’en-tête de contenu multipart avec sa délimitation. Le nouveau fichier reçoit une référence privée unique. Le profil est verrouillé durant la mise à jour, puis l’ancien fichier est supprimé après validation de la transaction. Une annulation conserve l’ancien fichier et ses métadonnées et nettoie le nouveau. La suppression effective du compte nettoie son CV de profil après validation de la transaction. Le blocage du compte préserve le CV.

### `GET /api/etudiant/profil/cv`

Aucun corps ni paramètre requis. La réponse `200` contient le fichier binaire et les en-têtes suivants.

| En-tête | Valeur |
|---|---|
| `Content-Type` | `application/pdf`, `application/msword` ou `application/vnd.openxmlformats-officedocument.wordprocessingml.document` selon le format validé lors du dépôt |
| `Content-Disposition` | `attachment` avec le nom original sécurisé. Les noms non ASCII utilisent le paramètre encodé `filename*`. |
| `Cache-Control` | `no-store` |

```js
const { data: blob, headers } = await axiosClient.get("/api/etudiant/profil/cv", {
  responseType: "blob",
});
// Lire Content-Disposition pour le nom proposé, avec cvProfilNomOriginal en secours.
```

### Erreurs R4

Les erreurs utilisent `{ status, error, message, fieldErrors }`. Pour une requête de téléchargement configurée avec `responseType: "blob"`, Axios peut aussi remettre le corps JSON d’erreur sous forme de `Blob`.

| Statut | Cas |
|---|---|
| `400` | Partie `cv` absente, fichier vide, non valide, trop volumineux ou enveloppe multipart au-delà de la limite. Le détail figure dans `fieldErrors.cv`. |
| `401` | Jeton absent ou invalide, ou compte bloqué selon les règles JWT existantes. Un jeton dont le compte n’existe plus est aussi rejeté par le filtre. |
| `403` | Rôle `ENTREPRISE` ou `ADMIN` sur les routes CV de profil. |
| `404` | Aucun CV dans le profil, fichier absent sur le disque, ou étudiant introuvable au moment de l’opération. En l’absence de CV, le message est « Aucun CV n'est enregistré dans votre profil. » |
| `415` | Corps du POST avec un type de contenu autre que `multipart/form-data`. |
| `500` | Échec de stockage, de lecture du fichier ou d’enregistrement des métadonnées. Une annulation de l’opération de remplacement préserve l’ancien CV. |

Exemple de fichier dont le contenu ne correspond pas à l’extension.

```json
{
  "status": 400,
  "error": "Requête invalide",
  "message": "Le fichier CV est invalide.",
  "fieldErrors": {
    "cv": "Le contenu du fichier ne correspond pas à son extension."
  }
}
```

Les réponses ne contiennent ni nom technique ni chemin serveur. Le fichier fourni dans `POST /api/offres/{offreId}/candidatures` demeure obligatoire et indépendant. Le téléchargement des CV de candidature conserve ses routes et ses règles.
