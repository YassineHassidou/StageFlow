# StageFlow — Rapport backend R8 pour ChatGPT

**Gestion administrative enrichie des utilisateurs** · 17 décembre 2026 · Java 17, Spring Boot, Spring Security, JPA, Hibernate, H2 et BCrypt.

## 1. Fonctionnalités réalisées

Un administrateur actif peut rechercher les comptes, corriger une adresse et changer un mot de passe avec confirmation. Les deux routes de consultation historiques, le blocage, le déblocage et la suppression restent disponibles. La modification porte sur l’utilisateur existant et conserve son identifiant. Aucun changement de rôle, de convention, d’envoi de courriel ni de frontend.

## 2. Fichiers créés

Les chemins Java sont relatifs à `src/main/java/com/stageflow/` et les tests à `src/test/java/com/stageflow/`.

- `dto/AdminIdentifiantsRequest.java` limite et valide les entrées.
- `controller/StageFlowR8IntegrationTest.java` vérifie l’API, les autorisations, les anciennes lignes, les fichiers et les accès concurrents.
- `dto/AdminIdentifiantsRequestTest.java` vérifie le traitement des blancs, de la confirmation et des secrets.
- `StageFlow_R8_Rapport_et_contrat_API.md` regroupe les résultats et le contrat frontend à la racine du projet.

## 3. Fichiers modifiés pour R8

| Domaine | Fichiers |
|---|---|
| Administration | `controller/AdminController.java`, `service/AdminService.java`, `dto/AdminUtilisateurResponse.java` |
| Compte et schéma | `entity/Utilisateur.java`, `repository/UtilisateurRepository.java`, `src/main/resources/schema.sql` |
| Connexion et création des comptes | `controller/AuthController.java`, `config/AdminSeedConfig.java`, `dto/LoginRequest.java`, `dto/RegisterEtudiantRequest.java`, `dto/RegisterEntrepriseRequest.java` |
| Sécurité | `security/JwtService.java`, `security/JwtAuthenticationFilter.java`, `security/UtilisateurDetails.java`, `security/UtilisateurDetailsService.java` |
| Vérification de l’identité lors des relectures métier | `controller/OffreController.java`, `service/OffreService.java`, `service/CandidatureService.java`, `service/EtudiantProfilService.java` |
| Erreurs | `exception/ApiFieldException.java`, `exception/ApiExceptionHandler.java` |
| Test de conservation du CV après déblocage | `controller/EtudiantCvProfilIntegrationTest.java` dans les tests |
| Documentation et scénarios | `docs/API-REPRISE.md`, `postman/StageFlow.postman_collection.json` |

Le dépôt contenait déjà des modifications R1 à R7, des fichiers non suivis et des fichiers H2 modifiés. Cette liste décrit les interventions R8. Aucun reset, commit ou push. Le filtre de sécurité existant protège déjà tout `/api/admin/**`. L’authentification est portée par le contrôleur et les classes de sécurité, sans service AuthService distinct.

## 4. Schéma et migration

`utilisateurs.version_jeton BIGINT DEFAULT 0 NOT NULL` est la seule colonne ajoutée. Le script H2 ajoute la colonne si la table existe et si la colonne manque. Hibernate la définit aussi à la création du schéma. Les anciennes lignes démarrent à zéro, sans réécriture globale des e-mails ni des mots de passe. La colonne e-mail garde sa contrainte UNIQUE. Les écritures applicatives des nouvelles adresses sont normalisées. Aucun index supplémentaire sur une colonne artificielle de nom.

## 5. Liste unifiée

Les trois rôles sont visibles. Le serveur utilise une lecture polymorphe JPA de la hiérarchie JOINED et construit des DTO sans parcourir les relations avec les stages. Recherche et tri sont réalisés en mémoire sur la liste. Aucun appel par utilisateur. L’identité scolaire et les références de fichiers restent privées.

## 6. Champs modifiables

L’e-mail est obligatoire. Les champs facultatifs sont `motDePasse` et `confirmationMotDePasse`. Toute propriété supplémentaire provoque le rejet de la requête. Le compte reste bloqué s’il l’était déjà. Le service verrouille la cible, vérifie la disponibilité de l’adresse, puis applique les changements dans une transaction et force l’écriture avant de retourner le DTO.

## 7. E-mail

Les nouvelles adresses suivent les mêmes règles à l’inscription et à la modification. Les collisions entre rôles sont refusées. Les anciennes variantes de casse restent accessibles par correspondance exacte. En l’absence de correspondance exacte, la connexion refuse de choisir entre plusieurs variantes historiques. La vérification applicative est complétée par la contrainte SQL, avec traduction du doublon en 409.

## 8. Mot de passe

BCrypt est utilisé via le PasswordEncoder existant. Un changement effectif entraîne un seul encodage. Une valeur absente ou vide sans confirmation renseignée laisse le hash inchangé. La longueur maximale est mesurée en octets UTF-8. Les mots de passe et confirmations ne sont jamais renvoyés dans les DTO ni incorporés aux messages d’erreur.

## 9. JWT

Avant R8, le sujet était l’e-mail. Le JWT incluait déjà l’id, mais le filtre validait la session à partir de l’adresse. Le filtre utilise désormais l’id signé et vérifie la version, l’état, le rôle et le sujet. Le contrôle d’identité est répété lorsque les anciens services relisent un compte par e-mail. Pour un changement d’identifiants, même un retour ultérieur à l’adresse précédente ne réactive pas un ancien jeton.

## 10. Protection administrative

Les administrateurs sont en lecture seule pour tous les comptes ADMIN. Le serveur protège également le compte connecté et le dernier administrateur actif. Un JWT étudiant ou entreprise n’autorise aucune route administrative.

## 11. Blocage et déblocage

Le blocage révoque les sessions et conserve les ressources métier. Après déblocage, l’utilisateur se reconnecte avec les identifiants courants. Le test R4 recharge la version actuelle avant d’émettre un nouveau JWT de test après déblocage, avec la même assertion de contenu du CV. Un test R8 vérifie explicitement que l’ancien jeton reste refusé.

## 12. Suppression et intégrité

StageFlow conserve la suppression physique. Pour un étudiant, les tests vérifient les deux sources de CV, les stages en cours et terminés, les évaluations et le maintien des offres. Pour une entreprise, ils vérifient la suppression des offres concernées et la conservation du CV de profil de l’étudiant. Un dossier tiers et ses fichiers servent de témoins. Avant suppression, les tests comparent toutes les colonnes des tables de profils, d’offres, de candidatures et d’évaluations avant et après modification, blocage et déblocage.

## 13. Tests exécutés

Commande exécutée avant et après les changements, `.\mvnw.cmd test`. Bases H2 en mémoire, comptes fictifs et répertoires temporaires. Les 144 tests initiaux ont réussi. L’exécution finale Maven du 17 décembre 2026 à 02 h 08 a pris 1 min 32 s et a produit BUILD SUCCESS.

| Suite | Réussis | Échecs | Erreurs | Ignorés |
|---|---:|---:|---:|---:|
| Historique R1 à R7, dont 15 tests R6 et 45 tests R7 | 144 | 0 | 0 | 0 |
| StageFlowR8IntegrationTest | 42 | 0 | 0 | 0 |
| AdminIdentifiantsRequestTest | 4 | 0 | 0 | 0 |
| **Total** | **190** | **0** | **0** | **0** |

Les rapports Maven se trouvent dans `target/surefire-reports/`. Le journal de la dernière exécution se trouve dans `target/r8-verif2.log`. Ces fichiers de construction sont temporaires.

## 14. Concurrence

- Deux requêtes simultanées sur des comptes différents, même adresse à la casse près, avec modification de mot de passe. Une réponse 200 et une réponse 409 avec `fieldErrors.email`. Le compte perdant conserve son e-mail, son hash et sa version. H2 a effectivement déclenché la contrainte d’unicité pendant les essais.
- Deux modifications concurrentes de mot de passe sur le même compte. Deux réponses 200 après sérialisation, version passée de 0 à 2, un seul des deux secrets finaux accepté et jeton initial rejeté.
- Deux requêtes ont été utilisées, sans simulation de charge à grande échelle.

## 15. Comparaison avec le projet de référence

Analyse directe de `routes/api.php`, `app/Http/Controllers/Api/AdminController.php`, `app/Models/User.php`, du middleware de rôle, de l’authentification et de `src/pages/Admin.jsx`. Laravel inclut les comptes ADMIN et ceux supprimés logiquement. React affiche notamment le nom, le rôle, le statut, le code étudiant, l’entreprise, la fonction et le programme quand ils existent. La recherche est textuelle et locale. Le filtre de stage de l’onglet étudiants ne s’applique pas à la liste des comptes. Les différences de validation et de gestion des sessions sont détaillées à la fin du contrat.

## 16. Points de vigilance

Le premier lancement du wrapper a été bloqué par les permissions du cache Maven. La relance autorisée a permis d’exécuter les suites. Les avertissements SQL de doublon attendus pendant les tests de concurrence ne correspondent pas à des erreurs Maven. Les listes ne sont pas paginées. Les anciennes adresses ambiguës ne sont pas fusionnées automatiquement. La détection des collisions SQL historiques cible le format d’index H2 utilisé par le projet.

## 17. Vérifications restantes

Les 25 scénarios du dossier Postman R8 ont été contrôlés pour la syntaxe du JSON et des scripts. Le Runner Postman et le frontend n’ont pas été exécutés. La migration a été exercée sur un schéma historique synthétique. Aucune migration ni réinitialisation de la base réelle. Au déploiement, vérifier sur une copie les variantes d’e-mails historiques et la colonne de version, puis contrôler le formulaire et la reconnexion dans le navigateur.

## 18. Prérequis pour R9

Conserver la confirmation administrative R6, les droits par propriétaire et les tests R7 et R8. Selon la feuille de route, la prochaine phase devra définir le stockage privé de la convention PDF officielle, son dépôt administratif, son contrôle lors de la confirmation et les droits de téléchargement des participants. Aucune fonctionnalité R9 ou R10 n’a été engagée.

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
