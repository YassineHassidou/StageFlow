# Contrats API de reprise

Chaque phase ajoute ici son contrat d’endpoints.
## Phase R1

### `GET /api/offres`
- **Accès :** utilisateur authentifié (`ETUDIANT`, `ENTREPRISE` ou `ADMIN`), règles JWT existantes.
- **Requête :** paramètres facultatifs `keyword` (titre/description) et `secteur`; aucun corps.
- **Réponse 200 :** tableau DTO avec `id`, `titre`, `description`, `duree`, `secteur`, `datePublication`, `dateLimite`, `nomEntreprise`, `statut`, `visible`. Seules les offres ouvertes, visibles et non expirées sont renvoyées; filtres conservés. Les valeurs nulles historiques sont interprétées comme `OUVERTE` et `true`.
- **Erreurs :** `401` non authentifié, `403` rôle refusé; enveloppe `{ status, error, message, fieldErrors }`.

### `GET /api/offres/{id}`
- **Accès :** utilisateur authentifié. Étudiant et entreprise non propriétaire reçoivent `404` si l’offre est fermée ou masquée; entreprise propriétaire et admin peuvent la consulter.
- **Requête :** aucun corps.
- **Réponse 200 :** DTO offre avec `id`, `titre`, `description`, `duree`, `secteur`, `datePublication`, `dateLimite`, `nomEntreprise`, `statut`, `visible`.
- **Erreurs :** `401` non authentifié, `403` rôle refusé, `404` offre absente ou fermée/masquée pour le demandeur; enveloppe `{ status, error, message, fieldErrors }`.

### `POST /api/offres`
- **Accès :** `ENTREPRISE` (règle inchangée).
- **Requête :** JSON existant `titre`, `description`, `duree`, `secteur`, `dateLimite`.
- **Réponse 201 :** DTO offre existant, avec `statut=OUVERTE` et `visible=true` ajoutés.
- **Erreurs :** `400` validation, `401` non authentifié, `403` mauvais rôle; enveloppe `{ status, error, message, fieldErrors }`.

### `PUT /api/offres/{id}`
- **Accès :** `ENTREPRISE`, propriétaire uniquement (règle inchangée).
- **Requête :** JSON existant `titre`, `description`, `duree`, `secteur`, `dateLimite`.
- **Réponse 200 :** DTO offre incluant `statut` et `visible`.
- **Erreurs :** `400` validation, `401` non authentifié, `403` non propriétaire ou mauvais rôle, `404` offre absente; enveloppe `{ status, error, message, fieldErrors }`.

### `DELETE /api/offres/{id}`
- **Accès :** `ENTREPRISE`, propriétaire uniquement.
- **Requête :** aucun corps.
- **Réponse 204 :** suppression si aucune candidature n’existe.
- **Erreurs :** `401` non authentifié, `403` non propriétaire ou mauvais rôle, `404` offre absente, `409` si des candidatures existent, message exact `Cette offre a des candidatures : clôturez-la plutôt que de la supprimer`; enveloppe `{ status, error, message, fieldErrors }`.

### `GET /api/entreprise/offres`
- **Accès :** `ENTREPRISE` (règle inchangée).
- **Requête :** aucun corps.
- **Réponse 200 :** tableau des offres de l’entreprise avec les champs existants, `statut` et `visible` ajoutés à chaque DTO.
- **Erreurs :** `401` non authentifié, `403` mauvais rôle; enveloppe `{ status, error, message, fieldErrors }`.

### `PATCH /api/entreprise/offres/{id}/cloturer` — nouvel endpoint
- **Accès :** `ENTREPRISE`, propriétaire uniquement.
- **Requête :** aucun corps.
- **Réponse 200 :** DTO offre avec `statut=FERMEE` et sa valeur actuelle `visible`.
- **Erreurs :** `401` non authentifié, `403` non propriétaire ou mauvais rôle, `404` offre absente, `409` offre déjà fermée avec le message `Cette offre est déjà clôturée.`; enveloppe `{ status, error, message, fieldErrors }`.

### `GET /api/admin/offres` — nouvel endpoint
- **Accès :** `ADMIN` uniquement.
- **Requête :** aucun corps.
- **Réponse 200 :** tableau avec `id`, `titre`, `secteur`, `duree`, `dateLimite`, `statut`, `visible`, `nomEntreprise`, `nombreCandidatures` pour toutes les offres.
- **Erreurs :** `401` non authentifié, `403` rôle refusé; enveloppe `{ status, error, message, fieldErrors }`.

### `PATCH /api/admin/offres/{id}/visibilite` — nouvel endpoint
- **Accès :** `ADMIN` uniquement.
- **Requête :** aucun corps.
- **Réponse 200 :** même DTO résumé que `GET /api/admin/offres`, `visible` basculé et compte actualisé.
- **Erreurs :** `401` non authentifié, `403` rôle refusé, `404` offre absente; enveloppe `{ status, error, message, fieldErrors }`.

### `POST /api/offres/{offreId}/candidatures`
- **Accès :** `ETUDIANT` (règle inchangée).
- **Requête :** multipart existant `cv` (requis actuellement) et `diplome` facultatif.
- **Réponse 201 :** DTO candidature existant.
- **Erreurs :** `400` offre fermée ou masquée avec le message exact `Cette offre n'accepte plus de candidatures`, ou date limite dépassée; `409` candidature déjà existante; `401` non authentifié, `403` mauvais rôle; enveloppe `{ status, error, message, fieldErrors }`.
## Phase R2

Offres enrichies sans changement de routes. Les nouveaux champs de réponse sont `places`, `lieu`, `competences`, `dateDebut`, `dateFin`. Les lignes H2 existantes sans valeur de places sont exposées avec `places=1`; les dates, lieu et compétences absents restent nuls.

### `POST /api/offres`
- **Accès :** `ENTREPRISE`, inchangé.
- **Requête :** JSON existant `titre`, `description`, `duree`, `secteur`, `dateLimite`; champs R2 facultatifs `places` (entier >= 1, défaut 1), `lieu`, `competences`, `dateDebut`, `dateFin`.
- **Réponse 201 :** DTO offre existant, complété par les cinq champs R2.
- **Erreurs :** `400` si `places < 1` ou si `dateFin` précède `dateDebut`, avec l’enveloppe habituelle `{ status, error, message, fieldErrors }`; `401` non authentifié, `403` rôle refusé.

### `PUT /api/offres/{id}`
- **Accès :** `ENTREPRISE`, propriétaire uniquement, inchangé.
- **Requête :** champs de base existants obligatoires (`titre`, `description`, `duree`, `secteur`, `dateLimite`); champs R2 facultatifs (`places`, `lieu`, `competences`, `dateDebut`, `dateFin`). L’absence d’un champ R2 conserve sa valeur précédente. La vérification des dates compare toute date fournie à l’autre date déjà enregistrée, même si une seule des deux est modifiée.
- **Réponse 200 :** DTO offre avec les champs R2.
- **Erreurs :** `400` si places est inférieur à 1 ou si la date de fin effective précède la date de début effective; `401` non authentifié, `403` non propriétaire ou rôle refusé, `404` offre absente; enveloppe `{ status, error, message, fieldErrors }`.

### `GET /api/offres` et `GET /api/offres/{id}`
- **Accès :** règles R1 inchangées.
- **Requête :** mêmes paramètres que R1 pour la liste; aucun corps.
- **Réponse 200 :** mêmes DTO offre qu’en R1, complétés par `places`, `lieu`, `competences`, `dateDebut`, `dateFin`.
- **Erreurs :** règles R1 inchangées; enveloppe `{ status, error, message, fieldErrors }`.

### `GET /api/entreprise/offres`
- **Accès :** `ENTREPRISE`, inchangé.
- **Requête :** aucun corps.
- **Réponse 200 :** mêmes DTO de ses offres qu’en R1, complétés par `places`, `lieu`, `competences`, `dateDebut`, `dateFin`.
- **Erreurs :** `401` non authentifié, `403` rôle refusé; enveloppe `{ status, error, message, fieldErrors }`.

### `GET /api/admin/offres`
- **Accès :** `ADMIN`, inchangé.
- **Requête :** aucun corps.
- **Réponse 200 :** DTO résumé R1, complété par `places`, `lieu`, `competences`, `dateDebut`, `dateFin`.
- **Erreurs :** `401` non authentifié, `403` rôle refusé; enveloppe `{ status, error, message, fieldErrors }`.
### `PATCH /api/entreprise/offres/{id}/cloturer`
- **Accès :** `ENTREPRISE`, propriétaire uniquement, règles R1 inchangées.
- **Requête :** aucun corps.
- **Réponse 200 :** DTO complet de l’offre clôturée, avec `places`, `lieu`, `competences`, `dateDebut`, `dateFin` en plus des champs R1.
- **Erreurs :** règles R1 inchangées (`401`, `403`, `404`, `409`); enveloppe `{ status, error, message, fieldErrors }`.

### `PATCH /api/admin/offres/{id}/visibilite`
- **Accès :** `ADMIN` uniquement, règles R1 inchangées.
- **Requête :** aucun corps.
- **Réponse 200 :** DTO résumé admin, avec les champs R2 ajoutés et `visible` basculé.
- **Erreurs :** règles R1 inchangées (`401`, `403`, `404`); enveloppe `{ status, error, message, fieldErrors }`.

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
| `cv` | Fichier | Obligatoire. PDF, DOC ou DOCX. Maximum 5 Mo pour le fichier. La limite technique de la requête multipart est de 6 Mo, enveloppe incluse. |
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

## Phase R5 — CV par candidature et téléchargement

R5 remplace la règle R3 qui exigeait systématiquement la partie fichier `cv` : cette partie est désormais facultative. Une candidature reste impossible sans aucun CV valable. Les règles R1–R4 demeurent en vigueur (compte étudiant actif, offre ouverte/visible/non expirée, candidature unique, motivation et identité complètes, JWT et validations de fichiers).

### Dépôt d'une candidature

`POST /api/offres/{offreId}/candidatures` — réponse `201 Created`, authentification Bearer, rôle `ETUDIANT`, corps `multipart/form-data`.

| Partie | Type | Règle |
|---|---|---|
| `cv` | fichier | Facultatif si un CV de profil existant et lisible est disponible. Si fourni, il doit être valide et devient le CV spécifique prioritaire. |
| `motivation` | texte | Obligatoire, 20 à 3 000 caractères après normalisation. |
| `diplome` | texte | Facultatif, champ historique de la candidature. |
| `nom`, `prenom`, `cne`, `cni`, `diplomes`, `province`, `ville`, `dateNaissance`, `lieuNaissance` | texte | Facultatifs dans la requête si les données existantes permettent déjà une identité effective complète; des valeurs fournies mettent à jour le profil dans la transaction de dépôt. `dateNaissance` respecte `YYYY-MM-DD`. |

Le serveur choisit les références de fichiers à partir du compte du JWT et n'accepte ni chemin ni identifiant de CV fourni par le client. Une partie `cv` absente utilise le CV de profil courant. Une partie fichier présente mais invalide fait échouer la requête, même si un CV de profil est disponible. Une partie texte portant le nom `cv` est refusée.

Le fichier spécifique est validé selon les règles R4 : PDF, DOC ou DOCX, contenu cohérent, non vide, maximum 5 242 880 octets. La requête multipart peut atteindre 6 291 456 octets afin de laisser la marge d'encapsulation. Le champ historique `diplome` reste distinct du champ de profil `diplomes`.

En cas d'absence des deux sources, la réponse est `400` et `fieldErrors.cv` indique : `Veuillez joindre un CV ou ajouter un CV à votre profil.` Si les métadonnées du CV de profil sont présentes mais que le fichier est absent ou illisible, `fieldErrors.cv` demande de joindre ou remplacer le document. Les erreurs de validation de fichier sont également associées à `fieldErrors.cv`.

Exemple sans partie fichier (profil déjà complet et possédant un CV) :

```js
const form = new FormData();
form.append("motivation", "Je souhaite approfondir mes compétences en développement.");
// Ajouter au besoin les champs R3 à compléter. Omettre cv utilise le CV de profil.
await axiosClient.post(`/api/offres/${offreId}/candidatures`, form);
```

Exemple avec CV spécifique :

```js
const form = new FormData();
form.append("cv", fichierCv);
form.append("motivation", "Je souhaite approfondir mes compétences en développement.");
await axiosClient.post(`/api/offres/${offreId}/candidatures`, form);
```

La réponse de dépôt (`201`) conserve les propriétés R3 et ajoute/confirme les informations CV suivantes :

```json
{
  "id": 15,
  "statut": "EN_ATTENTE",
  "aCv": true,
  "cvNomOriginal": "CV_Profil.pdf",
  "motivation": "Je souhaite approfondir mes compétences en développement.",
  "sourceCv": "PROFIL"
}
```

`sourceCv` vaut `PROFIL`, `CANDIDATURE` ou `null` pour une candidature historique sans référence de fichier. Une ancienne candidature qui possède une référence spécifique mais aucune colonne `source_cv` est interprétée comme `CANDIDATURE`. Les propriétés `aCv` et `cvNomOriginal` décrivent le document actuellement vérifiable et téléchargeable; elles peuvent être respectivement `false` et `null` lorsque le document attendu manque. La source reste l'origine choisie au dépôt.

### Politique de remplacement et dossiers historiques

Le code Laravel de référence utilise le fichier de candidature lorsqu'il existe, sinon le CV courant du profil de l'étudiant. StageFlow reproduit ce comportement pour les nouvelles candidatures en enregistrant explicitement la source `PROFIL` lorsque le CV de profil est utilisé. Le remplacement ultérieur du CV de profil change donc le document accessible pour ces candidatures `PROFIL` et son nom affiché. Les candidatures `CANDIDATURE` conservent leur propre fichier privé, indépendant du profil. Aucun nouveau CV spécifique n'est copié vers le profil.

La résolution dynamique est limitée aux candidatures explicitement marquées `PROFIL`. Une candidature historique sans source explicite ne bascule jamais vers le CV actuel du profil : sa référence spécifique historique est utilisée si elle existe, sinon le CV de cette candidature est indisponible. Le remplacement du profil ne supprime pas un fichier de candidature. Les téléchargements lisent le fichier dans la transaction de résolution afin d'éviter la course avec le remplacement du CV de profil.

### Consultation et téléchargement

Les réponses de `POST /api/offres/{offreId}/candidatures`, `GET /api/etudiant/candidatures`, `GET /api/entreprise/candidatures`, `PUT /api/candidatures/{id}/accepter` et `PUT /api/candidatures/{id}/refuser` exposent `aCv`, `cvNomOriginal` et `sourceCv` avec le sens ci-dessus, tout en conservant les champs existants. Les listes entreprise conservent les informations candidat autorisées et `diplomes`; elles n'exposent pas CNE, CNI ni le chemin de stockage.

`GET /api/candidatures/{id}/cv` retourne le document binaire (`200`), avec son type MIME, `Content-Disposition: attachment` au nom d'origine sécurisé et `Cache-Control: no-store`. L'accès est permis à l'étudiant propriétaire, à l'entreprise propriétaire de l'offre et à l'administrateur. Le contrôle d'accès précède la résolution du fichier. L'entreprise n'utilise pas `GET /api/etudiant/profil/cv`.

### Codes d'erreur R5

| Statut | Cas |
|---|---|
| `400` | Offre fermée, masquée ou expirée; motivation/identité invalide; aucune source CV; CV invalide, vide ou trop grand; CV de profil manquant lors du dépôt sans fichier; partie `cv` transmise comme texte. |
| `401` | JWT absent/invalide ou compte bloqué selon le filtre et les règles existants. |
| `403` | Rôle non autorisé ou utilisateur sans propriété sur la candidature/offre. |
| `404` | Offre/candidature inexistante ou document attendu indisponible au téléchargement. |
| `409` | Candidature en double, conflit CNE ou conflit CNI. |
| `400` | Dépassement de la limite multipart 6 Mo reconnu par le gestionnaire : réponse `400` avec `fieldErrors.cv`, comme pour un fichier supérieur à 5 Mo. |
| `500` | Erreur inattendue de stockage ou de lecture. |

Exemple de réponse lorsque aucun CV n'est disponible :

```json
{
  "status": 400,
  "error": "Requête invalide",
  "message": "Les données sont invalides.",
  "fieldErrors": {
    "cv": "Veuillez joindre un CV ou ajouter un CV à votre profil."
  }
}
```

Les erreurs binaires de téléchargement restent des réponses JSON d'erreur. Avec `responseType: "blob"`, le frontend doit lire le Blob JSON en cas de statut non-2xx. Pour le nom du téléchargement, utiliser `Content-Disposition`, avec `cvNomOriginal` de la candidature comme secours.


## Phase R6 - Cycle de stage, places et confirmation administrative

### Statuts et transitions

Les statuts sont `EN_ATTENTE`, `ACCEPTEE`, `REFUSEE`, `EN_COURS` et `TERMINEE`, stockes en texte. L'entreprise proprietaire peut accepter ou refuser uniquement une candidature `EN_ATTENTE`. L'acceptation exige une offre ouverte et une place libre. Le refus reste possible apres cloture de l'offre. Un administrateur actif peut confirmer uniquement une candidature `ACCEPTEE`, qui passe a `EN_COURS` et recoit `dateConfirmation`. R6 n'expose aucune action vers `TERMINEE`; la transition de fin avec evaluation appartient a R7.

La confirmation est possible sans convention PDF en R6. R9 ajoutera la convention obligatoire et R10 les e-mails. Aucun endpoint generique de changement libre de statut n'est expose.

### Capacite

`ACCEPTEE`, `EN_COURS` et `TERMINEE` consomment une place; `EN_ATTENTE` et `REFUSEE` n'en consomment pas. `placesAttribuees` est calcule a partir des candidatures et `placesRestantes = max(0, places - placesAttribuees)`. Pour une ancienne offre dont `places` est nul, la capacite effective vaut 1. Une offre complete n'est pas fermee automatiquement; les depots restent regis par les regles R1, mais aucune acceptation supplementaire n'est possible. Une offre masquee n'est pas consideree fermee.

Les mutations d'acceptation, refus, confirmation, cloture et capacite verrouillent l'offre avant la candidature. Le comptage et la mutation sont dans la meme transaction. La capacite ne peut pas etre reduite sous le nombre attribue. Une incoherence historique n'entraine aucune suppression ni retrogradation; les mises a jour sans changement de capacite restent permises et les acceptations supplementaires sont bloquees.

### Routes et droits

| Methode et route | Role | Parametres/corps | Reponse |
|---|---|---|---|
| `PUT /api/candidatures/{id}/accepter` | `ENTREPRISE` proprietaire | Aucun | `200 CandidatureResponse`, statut `ACCEPTEE` |
| `PUT /api/candidatures/{id}/refuser` | `ENTREPRISE` proprietaire | Aucun | `200 CandidatureResponse`, statut `REFUSEE` |
| `PUT /api/admin/candidatures/{id}/confirmer` | `ADMIN` actif | Aucun | `200 AdminCandidatureResponse`, statut `EN_COURS` et `dateConfirmation` |
| `GET /api/admin/candidatures?statut=ACCEPTEE` | `ADMIN` actif | filtre `statut` facultatif | tableau `AdminCandidatureResponse` |
| `GET /api/etudiant/candidatures?statut=EN_COURS` | `ETUDIANT` proprietaire | filtre facultatif | candidatures propres |
| `GET /api/entreprise/candidatures?offreId=8&statut=EN_COURS` | `ENTREPRISE` | filtres facultatifs et combinables | candidatures des offres propres |

Les filtres acceptent les cinq valeurs d'enum apres trim, sans sensibilite a la casse. Une valeur invalide retourne 400. Les listes sans filtre gardent leur comportement anterieur. Les droits de telechargement de `GET /api/candidatures/{id}/cv` ne changent pas.

### DTO et dates

Les reponses de capacite exposees dans les espaces concernes contiennent `places`, `placesAttribuees`, `placesRestantes`. Les listes calculent les compteurs par requete groupee. Le DTO administratif comprend notamment `id`, `dateCandidature`, `statut`, `offreId`, `offreTitre`, `nomEntreprise`, `etudiantId`, `etudiantNom`, `etudiantPrenom`, `etudiantEmail`, `etudiantFiliere`, `dateDebut`, `dateFin`, `dateConfirmation` et les trois champs de capacite. Les autres DTO conservent les champs R1-R5, dont motivation et metadonnees CV autorisees. `dateDebut` et `dateFin` viennent de l'offre. `dateConfirmation` est nullable pour l'historique. Aucun stage ne se termine automatiquement a date de fin.

Exemple apres acceptation (reponse complete conserve les autres champs R1-R5) :

```json
{
  "id": 15,
  "statut": "ACCEPTEE",
  "dateDebut": "2027-01-01",
  "dateFin": "2027-06-30",
  "dateConfirmation": null,
  "places": 3,
  "placesAttribuees": 1,
  "placesRestantes": 2
}
```

`PUT /api/admin/candidatures/15/confirmer` retourne le DTO administratif avec `statut: "EN_COURS"` et `dateConfirmation` ISO date-heure.

### Erreurs

Enveloppe conservee : `{ "status", "error", "message", "fieldErrors" }`.

| HTTP | Cas |
|---|---|
| `400` | filtre `statut` invalide |
| `401` | JWT absent/invalide ou compte bloque selon les regles existantes |
| `403` | role interdit ou entreprise non proprietaire |
| `404` | offre ou candidature inexistante |
| `409` | offre fermee lors de l'acceptation, capacite atteinte, transition interdite, confirmation repetee, reduction de capacite impossible |

Capacite atteinte : `Toutes les places de cette offre sont deja attribuees.` Reduction impossible : `Le nombre de places est insuffisant.` avec `fieldErrors.places` indiquant le nombre deja attribue.

### Migration et reference fonctionnelle

`src/main/resources/schema.sql` convertit la colonne H2 historique `candidatures.statut` (ENUM avec trois anciennes valeurs) en `VARCHAR(32)` avant Hibernate. Les lignes/statuts existants sont preserves; aucune candidature `ACCEPTEE` n'est convertie automatiquement. `date_confirmation` est nullable. La migration a ete verifiee sur un schema synth?tique H2, sans toucher la base reelle.

Le code Laravel de reference a une incoherence : l'acceptation entreprise passe directement a `EN_COURS`, alors que la confirmation admin de convention exige `ACCEPTEE` puis passe a `EN_COURS`. StageFlow suit sa roadmap : acceptation vers `ACCEPTEE`, confirmation admin vers `EN_COURS`. La reference exige une convention au moment de la confirmation; StageFlow l'autorise sans PDF en R6, avant l'obligation R9.

## R7 — Évaluation et fin de stage

Toutes les opérations exigent un JWT valide et un compte actif. L'identifiant de stage est celui de la **candidature**.

| Acteur | Requête | Résultat |
|---|---|---|
| Entreprise | `GET /api/entreprise/candidatures?statut=EN_COURS` | Ses stagiaires à évaluer |
| Entreprise propriétaire | `POST /api/entreprise/candidatures/{id}/terminer` | Candidature terminée et évaluation, HTTP 200 |
| Entreprise | `GET /api/entreprise/candidatures?statut=TERMINEE` | Ses évaluations avec étudiant et offre, filtre `offreId` facultatif |
| Étudiant | `GET /api/etudiant/candidatures?statut=TERMINEE` | Son historique avec titre, entreprise, dates et évaluation |
| Administrateur | `GET /api/admin/candidatures?statut=TERMINEE` | Tous les stages terminés avec étudiant, entreprise, offre et évaluation |

Les trois listes de candidatures incluent aussi ces champs sans filtre. Pour un dossier sans évaluation, y compris un ancien dossier terminé, `evaluation` vaut `null`. Les offres publiques ne contiennent aucune évaluation.

### Requête de fin de stage

Envoyer en `application/json` avec l'en-tête `Authorization: Bearer <JWT>`.

```json
{"note": 17, "commentaire": "Très bonne implication."}
```

- `note` est un entier JSON obligatoire de 0 à 20 inclus. Envoyer le nombre directement. Les chaînes, les décimaux même écrits `15.0`, les exposants et les booléens sont refusés.
- `commentaire` est un texte facultatif limité à 5 000 unités UTF-16. Une valeur absente, nulle, vide ou composée exclusivement d'espaces et de blancs devient `null`. Les sauts de ligne du texte sont conservés.
- Seuls ces deux champs sont utilisés. Le serveur détermine les dates, le statut et les parties concernées.

Extrait de réponse pour une fin anticipée

```json
{
  "id": 42,
  "statut": "TERMINEE",
  "dateFin": "2026-12-31",
  "dateFinReelle": "2026-12-16",
  "evaluation": {
    "id": 8,
    "note": 17,
    "commentaire": "Très bonne implication.",
    "dateEvaluation": "2026-12-16T15:30:00"
  }
}
```

La transaction verrouille l'offre puis la candidature. Elle crée l'évaluation unique et passe de `EN_COURS` à `TERMINEE`. Tout échec annule les deux écritures. La date prévue, la confirmation, le CV et le nombre de places attribuées sont conservés. Aucune route ne permet de changer librement le statut, de modifier une évaluation ou de la supprimer séparément.

| HTTP | Cause |
|---|---|
| 400 | JSON absent ou mal formé, ou validation avec `fieldErrors.note` et/ou `fieldErrors.commentaire` |
| 401 | Authentification absente ou invalide, compte bloqué |
| 403 | Rôle ou propriétaire incorrect |
| 404 | Candidature inexistante |
| 409 | Statut incompatible, évaluation existante ou conflit de verrouillage |
| 415 | Type de contenu incorrect |

Hibernate ajoute la colonne nullable `candidatures.date_fin_reelle` et la table `evaluations` avec une clé étrangère unique sur `candidature_id`. La suppression autorisée du dossier parent entraîne celle de son évaluation. Aucun historique artificiel n'est créé.

### Comparaison avec la référence Laravel et React

La migration `2026_12_04_000000_create_stageflow_tables.php` et les modèles `Candidature` et `Evaluation` confirment la relation unique. Dans `EntrepriseController::finishInternship`, Laravel valide la note entière obligatoire et le commentaire facultatif de 5 000 caractères maximum. La date prévue ne bloque pas la fin. Laravel écrit le jour courant dans `candidatures.date_fin` et utilise `TERMINE`. StageFlow conserve `TERMINEE` et distingue la date réelle de la date prévue de l'offre.

Dans `routes/api.php`, aucune route ne modifie ou ne supprime directement l'évaluation. Laravel la renvoie à l'entreprise lors du POST `/api/entreprise/stagiaires/{candidature}/fin`. Les listes entreprise ne la rechargent pas et `Entreprise.jsx` ne propose pas de relecture. StageFlow permet cette consultation à l'entreprise propriétaire.

`EtudiantController` charge l'évaluation avec les candidatures et les expériences du profil. `Etudiant.jsx` montre la note dans les candidatures et le commentaire dans l'historique. `AdminController` charge les évaluations avec les étudiants et `Admin.jsx` affiche note et commentaire dans la fiche étudiante. StageFlow utilise les listes de candidatures filtrées de R6 pour ces consultations.

## CONTRAT API R8 DÉFINITIF

### Accès et routes

Toutes les routes ci-dessous exigent un compte `ADMIN` actif et l’en-tête `Authorization: Bearer <JWT>`. L’identité de l’administrateur provient du contexte Spring Security. `{id}` est l’identifiant numérique du compte **cible**. Le client n’envoie jamais d’identifiant d’administrateur dans le JSON.

| Méthode | Chemin | Paramètres et résultat |
|---|---|---|
| GET | `/api/admin/utilisateurs` | `recherche` facultatif. 200, tableau unifié |
| PUT | `/api/admin/utilisateurs/{id}` | JSON des identifiants. 200, compte actualisé |
| PUT | `/api/admin/utilisateurs/{id}/bloquer` | Sans corps. 200, compte avec `actif: false` |
| PUT | `/api/admin/utilisateurs/{id}/debloquer` | Sans corps. 200, compte avec `actif: true` |
| DELETE | `/api/admin/utilisateurs/{id}` | Sans corps. 204, réponse vide. Suppression physique |
| GET | `/api/admin/etudiants` | 200, tableau étudiant historique |
| GET | `/api/admin/entreprises` | 200, tableau entreprise historique |

**Recherche.** Exemple `GET /api/admin/utilisateurs?recherche=salma`. Le serveur cherche une sous-chaîne sans tenir compte de la casse dans le prénom suivi du nom, la raison sociale, l’e-mail et le rôle. Les espaces extérieurs sont retirés. Une recherche absente ou vide renvoie tous les comptes, actifs ou bloqués. Un résultat vide vaut `[]`. Tri par rôle alphabétique, nom affiché, puis identifiant. Aucun paramètre distinct de rôle, d’état ou de pagination. La recherche utilise la liste polymorphe des comptes sans charger les dossiers de stage.

### Réponse complète de la liste unifiée

```json
[
  {"id":1,"email":"admin@example.test","role":"ADMIN","actif":true,"nom":"Administration","prenom":null,"nomEntreprise":null,"telephone":null},
  {"id":12,"email":"contact@example.test","role":"ENTREPRISE","actif":false,"nom":null,"prenom":null,"nomEntreprise":"Entreprise Exemple","telephone":null},
  {"id":42,"email":"salma@example.test","role":"ETUDIANT","actif":true,"nom":"Amrani","prenom":"Salma","nomEntreprise":null,"telephone":"0600000000"}
]
```

Chaque objet contient exactement huit propriétés. `id` est numérique, `actif` est booléen, `role` et `email` sont des chaînes. `nom`, `prenom`, `nomEntreprise` et `telephone` sont des chaînes ou `null`. Seul le modèle étudiant dispose d’un téléphone. Aucun secret, jeton, hash, référence de CV, CNE, CNI ou donnée de stage ne figure dans cette réponse.

| Cible | Consulter | Modifier e-mail ou mot de passe | Bloquer / débloquer | Supprimer |
|---|---|---|---|---|
| ETUDIANT | Oui | Oui, même bloqué | Oui | Oui |
| ENTREPRISE | Oui | Oui, même bloquée | Oui | Oui |
| ADMIN, y compris soi-même | Oui | Non | Non | Non |

Sur les comptes administrateurs, masquer toutes les actions d’écriture. Sur les autres comptes, afficher seulement l’action de blocage ou de déblocage adaptée à `actif`. La suppression n’a pas de mécanisme de restauration.

### Modifier un compte

`PUT /api/admin/utilisateurs/42` avec `Content-Type: application/json`. Pour conserver le mot de passe, omettre les deux champs concernés.

```json
{"email":"salma.nouvelle@example.test"}
```

Pour changer le mot de passe seul, répéter l’adresse actuelle. Pour changer les deux identifiants, envoyer par exemple ce corps fictif.

```json
{
  "email": "salma.nouvelle@example.test",
  "motDePasse": "ExempleFictif2026!",
  "confirmationMotDePasse": "ExempleFictif2026!"
}
```

- `email` est obligatoire, au format Jakarta `@Email`, avec au plus 255 caractères après nettoyage. Les espaces extérieurs sont supprimés et les nouvelles adresses sont mises en minuscules avec `Locale.ROOT`. L’unicité s’applique à tous les rôles, y compris aux comptes bloqués. Un compte peut garder son adresse. Les anciennes valeurs de casse différente sont conservées si le changement est purement typographique.
- La connexion `POST /api/auth/login` utilise `{"email":"salma.nouvelle@example.test","motDePasse":"ExempleFictif2026!"}`. La correspondance exacte après suppression des espaces extérieurs est prioritaire. À défaut une correspondance normalisée unique est admise. En cas d’ambiguïté historique, utiliser la casse exacte. Les nouvelles inscriptions normalisent aussi l’e-mail.
- `motDePasse` absent, nul ou égal à `""` conserve le hash existant si la confirmation est également absente, nulle ou vide. Une confirmation seule non vide est refusée. Deux chaînes vides ne réinitialisent jamais le mot de passe.
- Un nouveau mot de passe doit être une chaîne d’au moins 8 unités UTF-16, comme à l’inscription, et d’au plus 72 octets UTF-8 pour BCrypt. Les blancs seuls sont refusés. Les espaces significatifs sont conservés. `confirmationMotDePasse` doit être une chaîne non vide strictement identique. Un secret identique à l’actuel conserve le hash.
- Tout autre champ est refusé, même `id`, `role` ou `actif`. Aucun champ de profil ou de stage n’est modifiable ici. Aucune modification partielle en cas d’échec. Ne jamais envoyer une ligne complète du tableau comme corps du PUT.

**Réponse 200 du PUT de modification**, également représentative du déblocage.

```json
{"id":42,"email":"salma.nouvelle@example.test","role":"ETUDIANT","actif":true,"nom":"Amrani","prenom":"Salma","nomEntreprise":null,"telephone":"0600000000"}
```

**Réponse 200 du blocage** de ce même compte.

```json
{"id":42,"email":"salma.nouvelle@example.test","role":"ETUDIANT","actif":false,"nom":"Amrani","prenom":"Salma","nomEntreprise":null,"telephone":"0600000000"}
```

Les anciennes routes GET conservent leurs formats respectifs.

```json
[{"id":42,"nom":"Amrani","prenom":"Salma","filiere":"Informatique","email":"salma.nouvelle@example.test","telephone":"0600000000","actif":true}]
```

```json
[{"id":12,"nomEntreprise":"Entreprise Exemple","secteur":"Informatique","email":"contact@example.test","siteWeb":null,"actif":false}]
```

### Sessions et intégrité

Le JWT reste stateless. Son sujet est l’e-mail. Le serveur vérifie la signature et l’expiration, charge le compte par `id`, puis contrôle son état, l’e-mail, le rôle et la version `ver`. Un ancien JWT signé contenant l’identifiant et le rôle mais sans version correspond à la version zéro. Sans identifiant, il est rejeté. Une réattribution d’adresse à un autre compte ne transfère aucune session.

Un changement effectif d’e-mail ou de mot de passe incrémente une seule fois la version du compte. Le blocage effectif l’incrémente également. Après déblocage il faut se reconnecter. Une opération sans changement ne révoque rien. Les sessions administrateur et tierces restent valides. Le PUT ne retourne pas de jeton de remplacement. Le client du compte concerné reçoit 401 à la prochaine requête protégée avec son ancien JWT.

Une transaction verrouille le compte cible. La contrainte UNIQUE sur l’e-mail tranche une collision entre comptes. Après un conflit, conserver le formulaire et afficher l’erreur. Après succès, actualiser la liste sans remplacer le JWT administrateur. Les modifications et le blocage préservent les profils, CV, offres, places, candidatures, stages et évaluations. La suppression physique retire les ressources liées selon les règles R4 à R7, y compris les évaluations par cascade et les fichiers concernés après validation de la transaction.

### Erreurs JSON

```json
{
  "status": 400,
  "error": "Requête invalide",
  "message": "Les données sont invalides.",
  "fieldErrors": {"confirmationMotDePasse": "Les mots de passe ne correspondent pas."}
}
```

```json
{
  "status": 409,
  "error": "Conflit",
  "message": "Cette adresse e-mail est déjà utilisée.",
  "fieldErrors": {"email": "Cette adresse e-mail est déjà utilisée."}
}
```

| HTTP | Champ ou situation | Message |
|---|---|---|
| 400 | email | L’adresse e-mail est obligatoire. |
| 400 | email | L’adresse e-mail est invalide. |
| 400 | email | L’adresse e-mail ne doit pas dépasser 255 caractères. |
| 400 | motDePasse | Le mot de passe ne respecte pas les règles de sécurité. |
| 400 | confirmationMotDePasse | La confirmation du mot de passe est obligatoire. |
| 400 | confirmationMotDePasse | Les mots de passe ne correspondent pas. |
| 400 | Propriété inconnue | La requête contient un champ non autorisé. |
| 400 | Corps illisible | Le corps JSON est absent ou mal formé. |
| 400 | Blocage d’un administrateur, contrat historique | Un administrateur ne peut pas être bloqué. |
| 400 | Suppression d’un administrateur, contrat historique | Un compte administrateur ne peut pas être supprimé. |
| 401 | Session absente, invalide, bloquée ou expirée | Une authentification est requise. |
| 403 | Rôle insuffisant | Vous n’avez pas les droits nécessaires. |
| 403 | Modification ou déblocage d’un administrateur | Ce compte administrateur est protégé. |
| 404 | Identifiant inexistant | Utilisateur introuvable. |
| 409 | email | Cette adresse e-mail est déjà utilisée. |
| 409 | Conflit de verrouillage | Modification simultanée. Actualisez les données. |

Afficher les entrées de `fieldErrors` à côté des champs correspondants. Quand cet objet est vide, utiliser `message`. Pour la connexion, un compte bloqué reçoit 401 avec « Compte bloqué », des identifiants erronés donnent 401 avec « Identifiants invalides ».

### Écarts avec la référence et intégration frontend

Le contrôleur Laravel renvoie aussi les comptes supprimés logiquement. Son action de modification accepte un e-mail et n’évalue la règle `confirmed` que si `password` est rempli. Le formulaire React omet la confirmation si aucun mot de passe n’est saisi. StageFlow rejette une confirmation isolée non vide et les mots de passe composés de blancs. La référence protège le compte connecté contre sa suspension et sa suppression. StageFlow protège tous les administrateurs et conserve la suppression physique. La référence effectue la recherche dans React, y compris sur le code étudiant. StageFlow expose la recherche serveur sur les champs autorisés, sans publier d’identifiant scolaire. Les actions Laravel examinées ne révoquent pas explicitement les autres sessions lors de la modification.

- `src/api/adminApi.js` peut accueillir les appels GET unifié et PUT des identifiants. Réutiliser les fonctions de blocage, déblocage et suppression.
- `src/pages/AdminHome.jsx` doit adapter la liste, la recherche, le formulaire, les erreurs par champ, les confirmations et la protection des lignes ADMIN. Ne jamais préremplir les secrets.
- Vérifier la redirection 401 de `src/api/axiosClient.js` et la cohérence de `src/context/AuthContext.jsx`. Le routage existant de `src/App.jsx` et `src/routes/ProtectedRoute.jsx` suffit si la page actuelle est conservée.
- Dans Postman, utiliser le dossier R8 uniquement sur une instance de test. Fournir localement `r8TokenAdmin` et lancer le dossier complet dans le Runner. Les scénarios créent puis suppriment deux comptes fictifs. Après interruption, vérifier les comptes de test éventuellement restants.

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
