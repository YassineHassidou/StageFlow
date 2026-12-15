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