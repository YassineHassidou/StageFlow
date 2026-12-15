# Comparaison fonctionnelle StageFlow — projet de l’ami et projet actuel

> Analyse statique des sources des deux backends et des deux frontends. Aucun projet n’a été démarré et aucun code ami n’a été exécuté. Les réponses API décrites ci-dessous sont déduites des contrôleurs et peuvent varier en cas d’erreur de validation. Le périmètre « chez moi » désigne le backend dans `StageFlow` et le frontend dans `StageFlow FE`. Les composants et styles de l’ami ne sont pas des éléments à reprendre.

## 1. Résumé du projet de l’ami

| Sujet | Projet de l’ami | Votre projet |
|---|---|---|
| Backend | PHP 8.2+, Laravel 12, Eloquent, API sous `/api` | Java 17, Spring Boot 4.2.0, Spring MVC, Spring Security, Spring Data JPA |
| Frontend | React 19.3.1, Vite 8.3.4, React Router 7.18.5; fetch natif; Tailwind 4.3.3 et Base UI | React 18.3.1, Vite 6.0.5, React Router 6.28.1, Axios; CSS existant dans `StageFlow FE/src/styles` |
| Base de données | Configuration Laravel par défaut SQLite (`database/database.sqlite`); README demande MySQL. `.env` local non consulté. Migrations relationnelles | H2 fichier `./data/stageflow`, mode compatibilité MySQL; pilote MySQL également déclaré dans Maven |
| Authentification | Sessions Laravel et cookies Sanctum/CSRF pour le SPA, sessions stateful sur API; pas de JWT. Connexion/rôle actif par middleware. Routes Breeze supplémentaires de réinitialisation de mot de passe et vérification e-mail présentes côté web | JWT Bearer sans état, expiration configurée à 24 h, BCrypt, rôles Spring `ETUDIANT`, `ENTREPRISE`, `ADMIN` |
| Stockage | Disque Laravel `local`, fichiers privés en `storage/app/private` (CV individuel, CV par candidature et convention PDF). Uploads limités à 10 Mo et vérifiés en PDF. Job en queue pour e-mails de convention; pilote par défaut `database`, mailer par défaut `log` dans la configuration versionnée | CV sur disque local dans `./uploads`, limite multipart globale de 5 Mo; formats PDF/DOC/DOCX validés par le service. Pas de convention ni de service d’e-mail observé |
| Admin initial | Pas de création admin publique; README renvoie à une commande Artisan absente de `routes/api.php` | Admin initial injecté au démarrage depuis des propriétés configurables (valeurs de développement dans `application.properties`) |

La configuration Laravel permet MySQL/MariaDB/PostgreSQL, mais la valeur par défaut en l’absence de `.env` est SQLite, contrairement au README qui décrit MySQL. À confirmer au déploiement. Les valeurs locales `.env` n’ont pas été lues. Le téléchargement par l’entreprise du CV est autorisé pour une candidature qui dépend d’une offre dont elle est propriétaire; le stockage est configuré local et privé.

## 2. Fonctionnalités par rôle (projet de l’ami)

### Étudiant

1. Créer un compte avec nom, e-mail, mot de passe, code étudiant et filière; le profil étudiant est créé avec le compte.
2. Se connecter et se déconnecter par session; conserver l’utilisateur connecté via `/api/user`.
3. Parcourir les offres ouvertes et visibles, voir l’entreprise et savoir si l’on a déjà postulé; recherche textuelle côté navigateur dans la page étudiant.
4. Postuler une seule fois par offre, avec motivation (20 à 3 000 caractères), identité (prénom, nom, CNE, CNI), diplômes, province, ville, date et lieu de naissance, et CV PDF facultatif par candidature.
5. Consulter ses candidatures et leurs statuts, l’offre, l’entreprise et l’évaluation éventuelle.
6. Modifier son profil : téléphone, filière, niveau, CNE, CNI, diplômes, province, ville, date/lieu de naissance, prénom/nom.
7. Charger et télécharger son CV personnel privé; ce CV est distinct du CV joint à une candidature.
8. Consulter l’historique des stages terminés et l’évaluation (note/commentaire).

### Entreprise

1. Créer un compte entreprise (nom d’entreprise et fonction du contact) et ouvrir une session.
2. Créer une offre avec titre, description, places, durée, lieu, compétences et dates de stage.
3. Lister ses offres avec le nombre de candidatures, les modifier et les clôturer.
4. Lister/filtrer ses candidatures par état, voir les informations de l’étudiant, télécharger son CV et, si disponible, la convention.
5. Accepter ou refuser une candidature en attente; contrôler le propriétaire de l’offre, l’état ouvert et la capacité disponible.
6. Consulter les stagiaires en cours et clôturer leur stage en saisissant une note sur 20 et un commentaire facultatif.
7. Un e-mail prérempli `mailto:` peut être ouvert par le frontend dans certains cas, mais ce n’est pas un envoi serveur. L’envoi serveur de la convention est déclenché par les opérations du workflow décrites à la section 9.

### Administrateur

1. Consulter les étudiants avec profils, candidatures et évaluations; consulter toutes les offres et leur nombre de candidatures.
2. Masquer/rendre visible une offre pour l’espace étudiant sans la supprimer.
3. Lister tous les utilisateurs, y compris les comptes soft-deleted.
4. Modifier l’e-mail et éventuellement le mot de passe d’un utilisateur.
5. Suspendre/réactiver un compte, sans pouvoir suspendre son propre compte.
6. Supprimer un compte par soft delete, sans pouvoir supprimer son propre compte.
7. Consulter les conventions en attente de traitement ou en cours; charger/remplacer le PDF officiel partagé.
8. Confirmer une candidature à l’état `ACCEPTEE` après dépôt du document officiel; déclencher l’e-mail avec pièce jointe.
9. Relancer l’e-mail dont l’envoi a échoué; l’état d’envoi est suivi (`EN_ATTENTE`, `ENVOYE`, `ECHEC`).

### Autres rôles

Aucun rôle fonctionnel supplémentaire n’a été trouvé. Les inscriptions publiques n’acceptent que `etudiant` et `entreprise`; le rôle `admin` est géré séparément.

## 3. Modèle de données de l’ami

| Entité / table | Champs métier principaux | Relations et contraintes |
|---|---|---|
| `User` / `users` | id, name, email, password, role, statut, student_id, program, company_name, position, email_verified_at, deleted_at, timestamps | Soft delete; a un profil étudiant ou entreprise; unique sur e-mail; rôle étudiant/entreprise/admin |
| `Etudiant` / `etudiants` | id, user_id, prenom, nom, telephone, filiere, niveau, cv_path, cne, cni, diplomes, province, ville, date_naissance, lieu_naissance, timestamps | appartient à User (user_id unique, cascade); plusieurs candidatures; CNE et CNI uniques |
| `Entreprise` / `entreprises` | id, user_id, nom, secteur, adresse, site_web, timestamps | appartient à User (user_id unique, cascade); plusieurs offres |
| `Offre` / `offres` | id, entreprise_id, titre, description, places, duree, lieu, competences, date_debut, date_fin, statut, visible, timestamps | appartient à une entreprise; plusieurs candidatures; statut par défaut ouvert, visible par défaut |
| `Candidature` / `candidatures` | id, offre_id, etudiant_id, statut, motivation, cv_path, convention_path, date_debut, date_fin, convention_email_statut, timestamps | appartient à une offre et un étudiant; unique (offre_id, etudiant_id); une évaluation éventuelle; états `EN_ATTENTE`, `ACCEPTEE`, `EN_COURS`, `TERMINE`, `REFUSEE` |
| `Evaluation` / `evaluations` | id, candidature_id, note (0–20), commentaire, timestamps | une par candidature (candidature_id unique); créée à la fin du stage |
| `ConventionDocument` / `convention_documents` | id, path, timestamps | document PDF officiel partagé; l’application utilise l’enregistrement id 1 |
| tables Laravel de support | migrations, sessions/cache/jobs/failed_jobs/personal_access_tokens, etc. | support de framework; table notifications créée puis migration supprimée selon l’historique |

Relations métier : un compte a au plus un profil étudiant ou entreprise; une entreprise publie plusieurs offres; un étudiant postule à plusieurs offres; une candidature relie exactement un étudiant et une offre; une candidature peut avoir une seule évaluation. Les suppressions en cascade des profils/offres/candidatures peuvent effacer leurs enregistrements enfants; le soft delete utilisateur, lui, conserve les données associées.

## 4. API de l’ami

Base locale indiquée dans le README : `http://localhost:8000`; préfixe Laravel API : `/api`. Les endpoints applicatifs ci-dessous sont définis dans `routes/api.php`. Les réponses succès sont JSON sauf téléchargements et suppression 204. L’authentification est une session/cookie Sanctum avec CSRF, pas un en-tête Bearer.

| Méthode et URL | Rôle / accès | Corps ou paramètres | Réponse succès |
|---|---|---|---|
| GET `/api/user` | Session authentifiée | — | Utilisateur courant avec profils étudiant/entreprise |
| POST `/api/register` | Public | `name`, `email`, `password`, `password_confirmation`, `role`; pour étudiant `student_id`, `program`; pour entreprise `company_name`, `position` | `{user: ...}`, 201; session ouverte |
| POST `/api/login` | Public | `email`, `password`, `remember` optionnel | `{user: ...}`; session ouverte |
| POST `/api/logout` | Session | — | `{message: ...}`; session invalidée |
| GET `/api/etudiant/offres` | Étudiant actif | — | Liste offres ouvertes/visibles, entreprise et indicateur `deja_postule` |
| POST `/api/etudiant/offres/{offre}/candidatures` | Étudiant actif | `motivation`, `prenom`, `nom`, `cne`, `cni`, `diplomes`, `province`, `ville`, `date_naissance`, `lieu_naissance`, `cv` PDF facultatif | Candidature avec offre/entreprise/évaluation, 201 |
| GET `/api/etudiant/candidatures` | Étudiant actif | — | Ses candidatures avec offre, entreprise et évaluation |
| GET `/api/etudiant/profil` | Étudiant actif | — | `{user, etudiant, experiences}` |
| PUT `/api/etudiant/profil` | Étudiant actif | Champs profil ci-dessus; prénom/nom requis, autres champs facultatifs | Même structure que GET profil |
| POST `/api/etudiant/profil/cv` | Étudiant actif | multipart `cv` PDF, max 10 Mo | `{cv_path}` |
| GET `/api/etudiant/profil/cv` | Étudiant actif | — | Flux de téléchargement PDF |
| GET `/api/entreprise/offres` | Entreprise active | — | Ses offres avec `candidatures_count` |
| POST `/api/entreprise/offres` | Entreprise active | `titre`, `description`, `places`; `duree`, `lieu`, `competences`, `date_debut`, `date_fin` facultatifs | Offre créée, 201 |
| PUT `/api/entreprise/offres/{offre}` | Propriétaire entreprise | Champs d’offre partiels; peut aussi changer `statut` en `OUVERTE`/`FERMEE` | Offre actualisée avec nombre de candidatures |
| PATCH `/api/entreprise/offres/{offre}/cloturer` | Propriétaire entreprise | — | `{message}` |
| GET `/api/entreprise/candidatures` | Entreprise active | — | Ses candidatures, profils étudiants, indicateur `convention_disponible` |
| PATCH `/api/entreprise/candidatures/{candidature}` | Entreprise propriétaire | `{statut: ACCEPTEE ou REFUSEE}` | `{candidature}` actualisée |
| GET `/api/entreprise/candidatures/{candidature}/cv` | Entreprise propriétaire | — | Flux de téléchargement du CV de candidature, sinon CV de profil |
| GET `/api/entreprise/candidatures/{candidature}/convention` | Entreprise propriétaire, candidature acceptée/en cours/terminée | — | Convention officielle PDF |
| GET `/api/entreprise/stagiaires` | Entreprise active | — | Candidatures `EN_COURS` appartenant à l’entreprise |
| POST `/api/entreprise/stagiaires/{candidature}/fin` | Entreprise propriétaire, stage en cours | `{note: 0..20, commentaire?}` | Candidature terminée avec évaluation |
| GET `/api/admin/etudiants` | Admin actif | — | Profils étudiants, candidatures et évaluations |
| GET `/api/admin/offres` | Admin actif | — | Toutes les offres, entreprise et compteurs |
| PATCH `/api/admin/offres/{offre}/visibilite` | Admin actif | — | Offre après inversion de visibilité |
| GET `/api/admin/utilisateurs` | Admin actif | — | Comptes et profils, soft-deleted inclus |
| PUT `/api/admin/utilisateurs/{user}` | Admin actif | `email` obligatoire; `password`, `password_confirmation` facultatifs ensemble | Utilisateur actualisé avec profils |
| PATCH `/api/admin/utilisateurs/{user}/statut` | Admin actif, autre compte | `{statut: actif ou suspendu}` | `{id, statut}` |
| DELETE `/api/admin/utilisateurs/{user}` | Admin actif, autre compte | — | 204, soft delete |
| GET `/api/admin/conventions` | Admin actif | — | Candidatures `ACCEPTEE` ou `EN_COURS`, avec étudiant/entreprise |
| GET `/api/admin/convention-document` | Admin actif | — | `{available, updated_at}` |
| POST `/api/admin/convention-document` | Admin actif | multipart `fichier` PDF, max 10 Mo | `{available, updated_at}` |
| POST `/api/admin/conventions/{candidature}/confirmer` | Admin actif; candidature `ACCEPTEE` | — | `{candidature, message}`; passe à `EN_COURS`, met l’e-mail en queue |
| POST `/api/admin/conventions/{candidature}/relancer` | Admin actif; envoi `ECHEC`, stage en cours | — | `{message}`; 503 si la mise en queue échoue |

Les routes Laravel Breeze de session `/login`, `/register`, `/logout`, `/forgot-password`, `/reset-password`, `/verify-email/{id}/{hash}` et `/email/verification-notification` sont aussi déclarées dans `routes/auth.php` (avec des variantes web, non préfixées par `/api`). Le frontend examiné utilise les endpoints `/api/*`; il n’expose pas d’écran de mot de passe oublié, et les routes API ne forcent pas la vérification d’e-mail.

## 5. Frontend de l’ami : pages et routes

| Route | Page | Fonction principale |
|---|---|---|
| `/` | `Layout` | Page d’accueil publique UIC, pôles de formation, partenaires, étapes, contact et liens d’inscription/connexion |
| `/login` | `login.jsx` | Connexion, choix « se souvenir de moi », redirection selon rôle |
| `/register` | `incription.jsx` | Formulaire d’inscription étudiant/entreprise avec champs conditionnels |
| `/home` et `/Home` | `Home` | Récupère le compte courant puis redirige par rôle; page de secours |
| `/etudiant` | `Etudiant` | Tableau de bord à onglets : offres/recherche, candidature, suivi, profil/CV et expériences |
| `/entreprise` | `Entreprise` | Tableau de bord à onglets : offres (création/modification/clôture), candidatures (filtrage, décision, CV/convention) et stages/évaluation |
| `/admin` | `Admin` | Tableau de bord : étudiants, offres et visibilité, utilisateurs/statut/suppression/identifiants, conventions et relance e-mail |

Le routeur ne pose pas de garde centralisée visible; chaque tableau de bord interroge l’API et redirige en fonction des erreurs/session. Les fichiers CSS, composants d’interface et mise en page amis sont uniquement descriptifs ici et ne sont pas à réutiliser pour votre interface.

## 6. Comparaison fonctionnelle avec mon projet

| Fonctionnalité | Chez l’ami | Chez moi (Oui / Non / Partiel) | Remarque |
|---|---|---|---|
| Inscription étudiant et entreprise | Oui | Oui | Formulaires/DTO et API distincts chez vous; inscription ami générique par rôle |
| Connexion, déconnexion, rôles | Oui | Oui | Session Sanctum chez l’ami, JWT Bearer chez vous; votre interface protège les routes |
| Page publique et présentation | Oui | Oui | Votre landing page et vos styles existent; conserver les vôtres |
| Recherche d’offres | Oui, recherche client | Partiel | Votre API accepte `keyword` et `secteur`; valider que l’écran expose/filtre les deux |
| Détails d’une offre | Oui | Oui | Route dédiée chez vous |
| Créer/modifier une offre | Oui | Oui | Contrats de champs différents |
| Clôturer une offre | Oui | Non | Vous supprimez une offre; pas d’état ouverte/fermée |
| Supprimer une offre | Non, clôture préférée | Oui | Écart de règle métier; la suppression actuelle efface les candidatures associées |
| Nombre de places et contrôle de capacité | Oui | Non | Votre offre ne possède pas `places` |
| Visibilité d’offre par admin | Oui | Non | Pas de champ visible ni endpoint admin correspondant |
| Postuler une seule fois par offre | Oui | Oui | Contrainte unique chez vous aussi |
| Motivation de candidature | Oui, obligatoire | Non | Votre candidature ne contient pas ce champ |
| CV joint à chaque candidature | Oui, facultatif PDF | Partiel | Vous stockez un CV et son nom original, mais les règles d’upload/formulaire sont différentes; vérifier service |
| CV de profil réutilisable et téléchargeable par étudiant | Oui | Non | Vous n’avez pas d’endpoint CV de profil |
| CV DOC/DOCX | Non | Oui | Votre service accepte aussi DOC/DOCX; ami PDF seulement |
| Profil étudiant (coordonnées/formation) | Oui | Oui | Champs de base présents chez vous |
| Identité CNE/CNI, diplômes, naissance, lieu | Oui | Non | À ajouter si le besoin métier est confirmé |
| Suivi de candidature | Oui | Oui | Ami ajoute états `EN_COURS`, `TERMINE` et évaluation |
| Accepter/refuser une candidature | Oui | Oui | Chez vous, acceptation simple; ami a des contrôles de places et de transition |
| Gestion des stages en cours | Oui | Non | Pas d’entité/état correspondant chez vous |
| Fin de stage et évaluation /20 | Oui | Non | À créer au backend et à afficher au profil étudiant |
| Télécharger le CV d’un candidat | Oui | Oui | Endpoint entreprise existant chez vous avec contrôle de propriétaire |
| Télécharger la convention | Oui | Non | Pas de document convention chez vous |
| Déposer/remplacer la convention officielle | Oui | Non | Nouvelle entité, stockage et espace admin nécessaires |
| Confirmer le stage et envoyer convention par e-mail | Oui (workflow présent, transition incohérente, voir §9) | Non | Dépend d’une queue et d’un transport e-mail configurés |
| Relancer un e-mail en échec | Oui | Non | Aucune gestion de queue/e-mail de convention chez vous |
| Lister étudiants et entreprises côté admin | Oui | Oui | Vos endpoints admin listent les deux profils |
| Bloquer/réactiver utilisateur | Oui | Oui | Vos actions bloquer/débloquer correspondent au statut actif |
| Supprimer utilisateur | Oui, soft delete | Oui | Votre service supprime; comparer réversibilité et cascades |
| Modifier e-mail/mot de passe utilisateur | Oui | Non | À ajouter avec politique de validation et invalidation de sessions |
| Lister tous les utilisateurs et consulter leurs détails | Oui | Partiel | Votre admin liste étudiants/entreprises; aucune liste unifiée ni vue des états riche repérée |
| Pagination | Non repérée | Non repérée | Listes renvoyées en totalité dans les deux versions |
| Notifications intégrées | Non | Non | Table Laravel historique abandonnée; pas d’endpoint actif |

## 7. Conflits ou différences techniques à prévoir

1. **Framework et migration** : Laravel/PHP/Eloquent ne se transpose pas directement en Spring. Reproduire les règles de service et les migrations avec vos entités, repositories, DTOs, services et contrôleurs actuels; ne pas importer ses modèles ou conventions d’architecture.
2. **Versions** : ami Laravel 12/PHP 8.2+, React 19/Vite 8/Router 7/Tailwind 4; vous Spring Boot 4.2/Java 17, React 18/Vite 6/Router 6 et CSS plain. Reprendre les fonctionnalités sans imposer ses versions ni sa pile UI.
3. **Authentification** : session+cookies+CSRF et appels `credentials: include` chez l’ami contre JWT et `Authorization: Bearer`/localStorage chez vous. Conserver votre `AuthContext`, intercepteur Axios et sécurité stateless; réécrire les appels côté client, ne pas copier sa gestion CSRF/cookies.
4. **Rôles et statuts** : ami stocke les rôles minuscules `etudiant`, `entreprise`, `admin`, statut utilisateur `actif/suspendu`; vous avez enum majuscule et booléen `actif`. Son état de candidature comprend `EN_COURS`/`TERMINE`; votre enum s’arrête à `EN_ATTENTE`/`ACCEPTEE`/`REFUSEE`. Définir des transitions et mappings explicites avant les écrans.
5. **Champs d’offre** : ami `places`, `duree`, `lieu`, `competences`, `date_debut`, `date_fin`, `statut`, `visible`; vous `duree`, `secteur`, `dateLimite`, `datePublication` et lien entreprise. Déterminer le modèle produit à retenir et ses règles de validation; éviter un mapping silencieux `secteur` ↔ `competences`.
6. **Champs d’étudiant/entreprise** : chez l’ami, un `User` est lié à un profil; chez vous, l’héritage JPA `JOINED` place les propriétés communes dans `utilisateurs` et les sous-classes dans leurs tables. Champs `company_name`/`position` et `nom`/`secteur` ne coïncident pas avec `nomEntreprise`/`nomDirigeant`.
7. **Candidature** : ami utilise CV propre à candidature + motivation + données d’identité dans profil; vous avez `cvFichier`, `cvNomOriginal`, `diplome`, date/statut et relations. Planifier les migrations et DTOs; conserver l’unicité étudiant/offre et l’autorisation par propriétaire.
8. **Fichiers** : ami stockage privé Laravel, PDF seulement, 10 Mo; vous répertoire `./uploads`, PDF/DOC/DOCX et plafond 5 Mo pour toute requête multipart. Vérifier limites reverse proxy, format, taille, nom sûr, suppression et droits de téléchargement avant d’élargir. Ne pas rendre publiquement accessibles les CV ou conventions.
9. **Base** : ami configuration versionnée par défaut SQLite, README MySQL; vous H2 fichier persistant avec option MySQL déclarée. Choisir une base cible, vérifier transactions/verrous/contraintes uniques et écrire les migrations compatibles; les garanties `lockForUpdate` de la base amie ne se reportent pas automatiquement à H2.
10. **Dépendances** : votre frontend devra garder Axios et ses versions; l’ami utilise fetch et aucune dépendance Axios, Tailwind/Base UI et React plus récents. Réutiliser les comportements métier, pas ses composants/CSS ni une mise à niveau globale qui n’est pas nécessaire.
11. **E-mail/queue** : le job dépend du worker, d’une queue et d’un mailer réellement configurés; valeurs de configuration par défaut `database` et `log` ne prouvent pas qu’un e-mail sort. Prévoir statuts idempotents, journalisation et observabilité si cette fonction est reprise.
12. **Contrat API** : routes et clés diffèrent (ex. `/api/auth/login` + `motDePasse` côté vous; `/api/login` + `password` ami). Réécrire dans vos modules `src/api`, garder vos gardes de réponses/gestion d’erreurs et versionner les tests de contrat.

## 8. Plan de reprise par petites phases

Chaque phase se valide avec les tests unitaires/intégration Spring/JPA et les tests frontend existants ou des tests ciblés à ajouter avant livraison; vérifier aussi les rôles avec comptes de chaque type, les cas 401/403/404/409 et les fichiers téléchargés. Aucun test n’a été exécuté pour cette analyse.

1. **Clôture d’offre et visibilité** — Backend : ajouter statut ouvert/fermé et visibilité, endpoint de clôture et bascule admin; garder le propriétaire en contrôle. Frontend : ajouter actions dans vos écrans `EntrepriseOffresPage` et `AdminHome` en utilisant vos composants/badges/styles. Test : offre clôturée/masquée absente du catalogue étudiant; autre entreprise ne peut pas la modifier; historique conservé.
2. **Places disponibles** — Backend : champ entier `places`, transaction et contrôle du nombre d’acceptations concurrentes. Frontend : afficher les places et désactiver les candidatures/acceptations impossibles dans vos cartes/détails. Test : la dernière place ne peut être attribuée deux fois et une candidature refusée ne consomme pas une place.
3. **Motivation et données d’identité** — Backend : migration, validation DTO et profil pour motivation, CNE/CNI/diplômes/coordonnées de naissance. Frontend : ajouter les champs au formulaire de candidature et profil, sans changer votre mise en page. Test : champs requis/optionnels, unicité CNE/CNI et absence de fuite des données entre étudiants.
4. **CV étudiant privé** — Backend : endpoint de dépôt/téléchargement du CV de profil, validation cohérente (d’abord PDF 10 Mo ou maintien PDF/DOC/DOCX décidé), suppression de l’ancien fichier après remplacement. Frontend : formulaire et action télécharger dans `EtudiantProfilPage`. Test : accès propriétaire seulement, type/taille invalides refusés, ancien fichier supprimé après remplacement.
5. **CV par candidature et consultation côté entreprise** — Backend : permettre un CV facultatif indépendant par candidature et définir priorité CV candidature/profil au téléchargement; autoriser uniquement l’entreprise propriétaire et l’étudiant concerné. Frontend : dépôt depuis `OffreDetailPage`, téléchargement depuis `EntrepriseCandidaturesPage`. Test : les deux chemins de CV, candidature sans fichier, refus d’accès à une autre entreprise.
6. **Cycle étudiant de candidature** — Backend : formaliser transitions `EN_ATTENTE → ACCEPTEE/REFUSEE → EN_COURS → TERMINE`, règles anti double-traitement et dates de stage. Frontend : statuts/badges et vues existantes, intégrer l’étape de convention. Test : transitions autorisées/interdites, données historiques et concurrence.
7. **Évaluation de fin de stage** — Backend : entité une-par-candidature, note 0–20/commentaire, opération transactionnelle de fin. Frontend : formulaire dans l’espace entreprise et note/commentaire dans le profil et les candidatures étudiantes. Test : seule entreprise propriétaire clôture un stage en cours; évaluation unique et note bornée.
8. **Gestion admin enrichie** — Backend : modification contrôlée des identifiants et liste utilisateurs unifiée avec statut/soft delete si souhaité. Frontend : étendre `AdminHome` avec détails et formulaire dans votre style actuel. Test : admin seul; pas de modification/suppression de son propre compte; historique conservé selon stratégie choisie.
9. **Convention officielle** — Backend : entité document courant, upload privé PDF, endpoints de disponibilité, téléchargement autorisé et confirmation de candidature cohérente. Frontend : panneau admin et action entreprise dans vos vues existantes. Test : absence de document bloque la confirmation; droits vérifiés; remplacement ne casse pas les stages qui référencent l’ancien document.
10. **E-mail de convention** — Backend : job asynchrone avec retries/statuts/relance, transport et queue configurés. Frontend : état d’envoi admin et bouton de relance. Test : transport de test, pièce jointe correcte, échec puis relance, absence d’e-mail double en cas de répétition de requête.
11. **Finition/contrat complet** — Backend et frontend : documenter les noms de champs, erreurs et migrations; harmoniser les réponses avec `src/api` et vos DTOs. Test : parcours complet étudiant → entreprise → admin → stage terminé et contrôles de sécurité par rôle.

Commencer par les phases 1–4 apporte rapidement des fonctions simples utiles. Les phases 6, 9 et 10 dépendent d’un choix explicite de workflow métier et de l’infrastructure e-mail.

## 9. Fonctionnalités incomplètes, buggées ou risquées à ne pas reprendre telles quelles

1. **Transition d’acceptation et confirmation admin contradictoires** : le contrôleur entreprise reçoit `ACCEPTEE`, mais écrit immédiatement `EN_COURS` et peut déjà envoyer le mail. Or `confirmConvention` côté admin exige précisément une candidature encore `ACCEPTEE`. Cette voie de confirmation admin devient donc inaccessible après acceptation entreprise; le README décrit en plus un parcours où le contrôle admin précède le stage. Reconcevoir une seule séquence (acceptée → confirmation admin → en cours) et un seul déclencheur d’e-mail avant reprise.
2. **Clés de comptes étudiants incohérentes au premier accès** : l’inscription écrit `student_id` et `program` dans `users`, mais le profil initial reçoit `prenom = name`, `nom = ''` et `filiere` depuis `program`; une candidature corrige les noms plus tard. Prévoir une migration/normalisation cohérente et ne pas traiter le nom complet comme un prénom.
3. **Mise à jour du profil peut effacer un champ** : `updateProfile` transforme `cne` utilisateur en valeur fournie ou `null`; le formulaire envoie des champs optionnels vides sous forme `null`. La suppression volontaire ou l’absence du champ doit être distinguée avant de reprendre cette logique.
4. **Acceptation directe des champs d’offre dans la requête partielle** : les règles permettent des champs `sometimes`, mais `date_fin` utilise `after_or_equal:date_debut`; une mise à jour limitée à la date de fin peut dépendre de la valeur fournie plutôt que de la date de début déjà enregistrée. Couvrir les mises à jour partielles des dates.
5. **Stockage et base de données sont des choix de déploiement, pas des garanties** : SQLite par défaut contredit le README MySQL; `lockForUpdate` et contraintes doivent être vérifiés sur le moteur cible. Le disque local privé et la queue database nécessitent sauvegarde/worker; la configuration mail `log` ne livre pas les messages.
6. **E-mail et confirmation peuvent avoir des états ambigus** : après confirmation admin, le statut `EN_ATTENTE` est écrit avant la mise en queue; l’exception de queue est traitée, mais la validation des états et la répétition de l’action doivent rester atomiques/idempotentes. Le job attend des adresses e-mail et un fichier encore disponible; les erreurs finales ne sont pas visibles sans consultation admin.
7. **Pas de véritable envoi de mail d’acceptation dans l’espace entreprise** : le frontend prépare un lien Gmail/mailto dans les cas d’acceptation; il ne garantit ni l’envoi ni la livraison. Seul l’e-mail de convention est une tâche serveur.
8. **Vérification d’adresse e-mail non imposée sur le parcours API** : middleware et routes Breeze de vérification existent, mais le middleware `verified` n’est pas appliqué aux groupes `/api`; ne pas présenter le compte comme vérifié sans le faire respecter.
9. **Documentation/setup divergent** : README présente une commande Artisan de création admin et des chemins de dossiers qui ne correspondent pas aux fichiers/contrôleurs inventoriés; ne pas baser un déploiement ou la configuration de rôles uniquement sur ce texte.
10. **Frontend monolithique par rôle** : étudiant, entreprise et admin concentrent plusieurs panneaux et opérations dans un seul écran chacun. Reprendre leurs cas d’usage, mais les redistribuer dans vos pages/routes et composants existants pour conserver votre structure et faciliter la maintenance.
11. **Filtres d’entreprise uniquement côté interface** : le endpoint de candidatures renvoie la liste entière; le filtrage par statut est local et les listes ne montrent pas de pagination. Ne pas compter cela comme pagination ou recherche serveur.
12. **Écrans et routes non protégés par un garde commun dans le routeur ami** : la sécurité réelle repose sur l’API et les redirections des pages. Conserver vos `ProtectedRoute` et contrôles d’autorisation backend; le masquage d’un bouton ne suffit pas.
13. **Risques liés aux données personnelles** : identité (CNE/CNI, naissance), CV et commentaires d’évaluation sont sensibles. Limiter les champs et téléchargements aux rôles/relations nécessaires, définir conservation/suppression et ne jamais rendre le répertoire d’uploads public.
14. **Encodage à vérifier** : plusieurs textes français apparaissent avec des séquences mal décodées dans les sources consultées. Vérifier l’encodage réel et les réponses HTTP avant de copier des libellés ou messages; vos fichiers doivent rester UTF-8 sans BOM conformément à vos règles.

---

**Synthèse des manques prioritaires dans votre version :** (1) workflow de stage en cours/terminé avec évaluation, (2) convention officielle avec confirmation admin et e-mail, (3) profil étudiant enrichi et CV personnel séparé du CV de candidature, (4) clôture/visibilité des offres et quotas de places, (5) motivation et dossier d’identité détaillé pour les candidatures.