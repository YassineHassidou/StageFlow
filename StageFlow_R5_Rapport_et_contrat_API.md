# StageFlow — Rapport R5 et contrat API

## Résumé de l’implémentation

La phase R5, « CV par candidature et téléchargement par l’entreprise », est implémentée côté backend. Le frontend et les dépôts de référence n’ont pas été modifiés.

Le backend Laravel de référence utilise le CV spécifique de la candidature lorsqu’il existe, puis le CV courant du profil sinon. StageFlow reprend ce fonctionnement pour les nouvelles candidatures en enregistrant explicitement la source du CV :

- `CANDIDATURE` : le fichier joint est privé et indépendant du CV de profil.
- `PROFIL` : le téléchargement résout le CV courant du profil. Le remplacement de celui-ci peut changer le document accessible pour une candidature antérieure utilisant cette source.
- Une candidature historique sans source explicite ne bascule jamais vers le CV de profil. Son fichier spécifique est utilisé s’il existe.

Un fichier joint valide est prioritaire. Un fichier joint invalide fait échouer le dépôt, même si un CV de profil est disponible. Sans fichier joint ni CV de profil lisible, le dépôt est refusé avec une erreur dans `fieldErrors.cv`.

La règle StageFlow est plus stricte que le projet de référence, qui accepte l’absence de CV. StageFlow accepte PDF, DOC et DOCX jusqu’à 5 Mio; le projet de référence accepte le PDF jusqu’à 10 Mio.

## Modifications effectuées

- Ajout de `sourceCv` nullable à `Candidature`, avec les valeurs `PROFIL` et `CANDIDATURE`.
- Ajout des métadonnées de source aux réponses de candidature. `aCv` et `cvNomOriginal` décrivent le fichier actuellement disponible.
- Modification du dépôt R3 : la partie fichier `cv` est facultative si le profil a un CV valide et lisible.
- Sécurisation du téléchargement : contrôle des droits avant résolution du fichier, réponse binaire privée, `Cache-Control: no-store`.
- Protection contre les courses entre remplacement du CV de profil et téléchargement.
- Suppression d’entreprise : nettoyage ordonné des fichiers spécifiques à ses candidatures, sans supprimer les CV de profil des étudiants.
- Association des dépassements de taille détectés au champ `fieldErrors.cv`.

### Données et compatibilité

La nouvelle colonne `source_cv` est nullable. Hibernate l’ajoute avec `spring.jpa.hibernate.ddl-auto=update`; aucune table n’est supprimée ou recréée. Les anciennes candidatures avec `cvFichier` sont interprétées comme `CANDIDATURE`; celles sans source ni fichier gardent `sourceCv: null` et ne basculent pas vers le profil.

Les tests utilisent des bases H2 en mémoire et des répertoires temporaires. Le fichier de base H2 réel n’a pas été modifié durant cette tâche : son SHA256 est resté identique à sa valeur initiale. Aucun commit ni push n’a été effectué. Les modifications locales R1–R4 ont été conservées.

## Fichiers R5 concernés

**Créés :**

- `src/main/java/com/stageflow/entity/SourceCv.java`
- `src/main/java/com/stageflow/service/CvCandidatureBinaire.java`

**Modifiés :**

- `src/main/java/com/stageflow/entity/Candidature.java`
- `src/main/java/com/stageflow/dto/CandidatureResponse.java`
- `src/main/java/com/stageflow/dto/CandidatureEtudiantResponse.java`
- `src/main/java/com/stageflow/dto/CandidatureEntrepriseResponse.java`
- `src/main/java/com/stageflow/controller/CandidatureController.java`
- `src/main/java/com/stageflow/service/CandidatureService.java`
- `src/main/java/com/stageflow/service/CvStorageService.java`
- `src/main/java/com/stageflow/repository/CandidatureRepository.java`
- `src/main/java/com/stageflow/service/AdminService.java`
- `src/main/java/com/stageflow/exception/ApiExceptionHandler.java`
- `src/test/java/com/stageflow/controller/StageFlowR3IntegrationTest.java`
- `src/test/java/com/stageflow/controller/EtudiantCvProfilIntegrationTest.java`
- `src/test/java/com/stageflow/service/AdminServiceTest.java`
- `docs/API-REPRISE.md`
- `postman/StageFlow.postman_collection.json`

Le dépôt comportait déjà des modifications locales des phases précédentes; cette liste désigne les fichiers concernés par R5 et ne remplace pas l’historique Git.

## Tests exécutés

Commande : `.\mvnw.cmd test`

Résultat final : **84 tests exécutés, 0 échec, 0 erreur, 0 test ignoré**. La suite couvre les phases existantes et les parcours R5 suivants : CV de profil, CV spécifique prioritaire, remplacement du CV de profil, refus de fichier invalide ou trop volumineux, téléchargement avec vérification des droits, compatibilité des anciennes candidatures et suppression d’entreprise sans suppression du CV de profil.

La collection Postman contient huit requêtes R5. Leur exécution avec des comptes, offres et fichiers de test reste à faire pendant l’intégration frontend. Les tests valident le remplacement séquentiel; un test de charge dédié à la concurrence simultanée entre téléchargement et remplacement reste à prévoir.

## Intégration frontend à réaliser

- `CandidatureForm.jsx` : rendre le fichier facultatif si un CV de profil est disponible; permettre un CV spécifique prioritaire; ne valider le fichier que s’il est sélectionné; afficher `fieldErrors.cv`.
- `OffreDetailPage.jsx` : transmettre les métadonnées R4 au formulaire et indiquer quel CV sera utilisé.
- `EtudiantCandidaturesPage.jsx` : afficher `sourceCv`, `aCv`, `cvNomOriginal`; télécharger via `/api/candidatures/{id}/cv`.
- `EntrepriseCandidaturesPage.jsx` : télécharger via le même endpoint de candidature, jamais via le CV privé du profil.
- `candidaturesApi.js` : n’ajouter `cv` au `FormData` que si un fichier est sélectionné; télécharger en Blob; utiliser `Content-Disposition` pour le nom; décoder les erreurs JSON reçues en Blob.
- `profilApi.js` : conserver la lecture de `aCvProfil` et `cvProfilNomOriginal`; aucun changement de contrat backend de profil n’est requis pour R5.

R6 peut être préparée après l’intégration et la validation manuelle des parcours R5. Ses règles propres ne sont pas incluses dans cette phase.

---

# Contrat API R5 définitif

## Dépôt d’une candidature

`POST /api/offres/{offreId}/candidatures`

- Authentification : `Authorization: Bearer <token>`
- Rôle : `ETUDIANT`
- Corps : `multipart/form-data`
- Succès : `201 Created`

| Partie | Type | Règle |
|---|---|---|
| `cv` | Fichier | Facultatif si un CV de profil valide et lisible est disponible. Si fourni, il est prioritaire et spécifique à cette candidature. |
| `motivation` | Texte | Obligatoire, de 20 à 3 000 caractères après normalisation. |
| `diplome` | Texte | Facultatif, champ historique de la candidature. |
| `nom`, `prenom`, `cne`, `cni`, `diplomes`, `province`, `ville`, `dateNaissance`, `lieuNaissance` | Texte | Facultatifs si le profil existant permet déjà une identité complète. Les valeurs fournies peuvent compléter/modifier le profil dans la transaction du dépôt. |

`dateNaissance`, lorsqu’elle est fournie, respecte `YYYY-MM-DD`. Le champ candidature historique `diplome` reste distinct du champ de profil `diplomes`.

Formats du fichier : PDF, DOC, DOCX. Taille maximale : **5 242 880 octets**. Taille multipart maximale configurée : **6 291 456 octets**. Les fichiers vides, trop volumineux, d’extension interdite ou au contenu incohérent sont refusés. Le client ne peut transmettre ni chemin de stockage ni identifiant de CV.

Règles de sélection :

1. Si `cv` contient un fichier valide, `sourceCv` vaut `CANDIDATURE`.
2. Si `cv` est omis et qu’un CV de profil lisible existe, `sourceCv` vaut `PROFIL`.
3. Si aucun document n’est disponible, la candidature est refusée.
4. Un fichier joint invalide provoque une erreur, même avec un CV de profil disponible.

L’identité effective doit être complète. La motivation doit respecter les règles R3. Le compte doit être actif; l’offre doit être ouverte, visible et non expirée; la candidature doit être unique par étudiant et offre. Le statut initial reste `EN_ATTENTE`.

### Réponse de dépôt

La réponse conserve les propriétés R3 existantes et ajoute/maintient les métadonnées suivantes :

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

`sourceCv` vaut `PROFIL`, `CANDIDATURE` ou `null` pour une candidature historique sans source déterminable. Une ancienne candidature avec `cvFichier` mais sans colonne source est traitée comme `CANDIDATURE`. `aCv` et `cvNomOriginal` reflètent le document actuellement disponible; ils peuvent valoir `false` et `null` si le document attendu est absent. La source enregistrée reste celle choisie au dépôt.

## Consultation des candidatures

`GET /api/etudiant/candidatures`

- Rôle : `ETUDIANT`; retourne uniquement les candidatures de l’étudiant authentifié.

`GET /api/entreprise/candidatures`

- Rôle : `ENTREPRISE`; retourne les candidatures des offres appartenant à cette entreprise.
- Le filtre optionnel existant `offreId` est autorisé uniquement pour une offre de cette entreprise.
- Les réponses conservent les champs existants et exposent notamment `motivation`, `diplome`, `diplomes`, `aCv`, `cvNomOriginal`, `sourceCv`.
- CNE, CNI et chemins physiques ne sont pas exposés.

Les réponses de dépôt, de ces deux listes, de `PUT /api/candidatures/{id}/accepter` et de `PUT /api/candidatures/{id}/refuser` conservent leurs autres propriétés et suivent la même convention CV.

## Téléchargement du CV associé à la candidature

`GET /api/candidatures/{id}/cv`

- Authentification JWT requise.
- Utilisateurs autorisés : étudiant propriétaire, entreprise propriétaire de l’offre, administrateur selon les règles existantes.
- Un autre étudiant, une entreprise tierce, un utilisateur non authentifié ou un compte bloqué est refusé.
- Succès `200` : corps binaire, `Content-Type` adapté, `Content-Disposition: attachment` avec le nom original sécurisé, `Cache-Control: no-store`.
- Le contrôle des autorisations intervient avant la résolution du document.
- L’entreprise utilise cet endpoint; aucun accès direct à `/api/etudiant/profil/cv` ne lui est accordé.

### Politique après remplacement

- `sourceCv=CANDIDATURE` : téléchargement du fichier spécifique. Aucun repli vers un autre CV si celui-ci manque.
- `sourceCv=PROFIL` : téléchargement du CV actuellement enregistré dans le profil. Un remplacement du CV de profil change le document accessible pour ces candidatures.
- Candidature historique avec `sourceCv=null` : utiliser uniquement son fichier spécifique s’il existe; ne jamais basculer automatiquement vers le profil.

Le remplacement du CV de profil ne supprime aucun fichier spécifique de candidature. Supprimer une candidature ne supprime pas le CV de profil de l’étudiant.

## Erreurs

Format général :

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

- **400** : aucune source de CV; fichier invalide, vide, trop volumineux ou mauvaise partie multipart; identité ou motivation invalide; offre fermée, masquée ou expirée.
- **401** : JWT absent/invalide ou compte bloqué selon les contrôles existants.
- **403** : rôle interdit ou absence de propriété sur la candidature.
- **404** : offre/candidature inexistante ou document attendu introuvable.
- **409** : candidature en double ou conflit CNE/CNI.
- **500** : erreur inattendue de stockage ou de lecture.

Pour un téléchargement avec `responseType: "blob"`, le client doit décoder le Blob JSON en cas de réponse non-2xx.
