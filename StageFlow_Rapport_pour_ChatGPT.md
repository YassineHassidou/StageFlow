# StageFlow — Rapport technique et fonctionnel pour ChatGPT

La prochaine phase prévue est **R3 « Motivation et identité de l’étudiant »**. R1 et R2 sont présentes dans le code local. R1 est commitée côté backend. R2 côté backend et les changements R1/R2 côté frontend sont encore locaux au moment de l’analyse. La validation de bout en bout reste à établir.

Ce rapport décrit l’état de l’analyse précédente, à partir des sources, des différences locales, de l’historique Git, de la documentation et des rapports de tests existants. Aucune application, suite de tests, collection Postman ou compilation frontend n’a été lancée pour cette analyse. Les contrats futurs hors de docs/API-REPRISE.md sont des propositions. Les identifiants sensibles et secrets ne figurent pas dans le document.

## 1. Présentation générale

StageFlow gère la publication d’offres de stage et le traitement des candidatures. Une entreprise publie une offre. Un étudiant cherche un stage, dépose son CV et suit sa candidature. L’entreprise propriétaire traite les candidatures reçues. L’administrateur gère les comptes et la visibilité des offres. Le suivi du stage après l’acceptation relève des phases à venir.

| Acteur | Responsabilités actuelles |
|---|---|
| Visiteur | Accueil public, inscription étudiant ou entreprise et connexion. |
| Étudiant (ETUDIANT) | Catalogue, détail, dépôt, suivi, téléchargement de son CV de candidature et modification de son profil. |
| Entreprise (ENTREPRISE) | Gestion de ses offres, consultation de leurs candidatures, téléchargement des CV et acceptation ou refus. |
| Administrateur (ADMIN) | Gestion des comptes étudiants et entreprises, liste des offres et modification de leur visibilité. |

L’accueil présente aussi les établissements comme public cible. Les rôles de l’application sont ceux du tableau.

| Projet | Chemin local | Technologies et état observé |
|---|---|---|
| Votre backend StageFlow | C:/Users/LENOVO/Desktop/StageFlow | Java 17, Spring Boot 4.2.0 déclaré dans le POM, Maven Wrapper, Spring MVC, Security, Data JPA, Hibernate, Jakarta Validation, Lombok, JJWT 0.12.6 et H2. Branche main en avance d’un commit sur la référence distante connue localement. |
| Votre frontend StageFlow | C:/Users/LENOVO/Desktop/StageFlow FE | React 18, Vite 6, React Router 6, Axios, JSX et CSS natif. Branche main avec modifications locales. |
| Backend de l’ami | C:/Users/LENOVO/Downloads/stageflow-backend-main/stageflow-backend-main | PHP 8.2+, Laravel 12, Eloquent, Sanctum, migrations et tests PHP. Sources accessibles. Historique Git absent de cette copie. |
| Frontend de l’ami | C:/Users/LENOVO/Downloads/stageflow--main/stageflow--main | React 19, Vite 8, React Router 7, fetch natif, Tailwind 4 et Base UI. Sources accessibles. Historique Git absent de cette copie. |

Dans votre backend, docs/ROADMAP-REPRISE.md fixe la feuille de route et docs/API-REPRISE.md documente R1/R2. docs/COMPARAISON-AMI.md décrit un état antérieur. Certaines observations historiques, comme l’absence de clôture ou de visibilité, ont été dépassées par R1. Le README backend porte surtout sur la configuration. Le frontend personnel contient un AGENTS.md avec ses conventions. Les environnements déployés, les branches distantes actualisées, la révision Git exacte des copies de l’ami et les données personnelles en base ou dans les CV restent hors du périmètre vérifié.

## 2. Architecture de votre backend

### Structure et responsabilités

Le point d’entrée est com.stageflow.StageFlowApplication. Les sources sont sous src/main/java/com/stageflow/.

| Dossier | Responsabilités |
|---|---|
| controller/ | AuthController, OffreController, CandidatureController, EtudiantProfilController et AdminController. Routes, validation des entrées et orchestration. Une partie de l’authentification et de l’écriture des offres est directement orchestrée dans les contrôleurs. |
| service/ | OffreService pour le catalogue, le détail, la clôture, la suppression et la visibilité. CandidatureService pour le dépôt, les décisions, les listes et les CV. EtudiantProfilService pour le profil. AdminService pour les comptes. CvStorageService, StoredCv et CvDownload pour les fichiers. |
| repository/ | Repositories JPA d’Utilisateur, Etudiant, Entreprise, Administrateur, Offre et Candidature. Requêtes de chargement des relations, filtres par propriétaire, compteurs et listes de détail. |
| entity/ | Entités et enums métier. |
| dto/ | Records d’entrée et de réponse. Vues distinctes des offres, candidatures, comptes et profils. |
| config/, security/, exception/ | Spring Security, JWT, initialisation de l’administrateur, enveloppe d’erreur et traitement des exceptions. |

### Entités et persistance

| Entité | Attributs importants et relations |
|---|---|
| Utilisateur | id, email unique, motDePasse encodé, role, actif. Héritage JPA JOINED vers Etudiant, Entreprise et Administrateur. |
| Etudiant | nom, prenom, telephone, filiere, niveau. Un étudiant peut déposer plusieurs candidatures. |
| Entreprise | nomEntreprise, secteur, nomDirigeant, adresse, siteWeb. Une entreprise peut publier plusieurs offres. |
| Administrateur | nom et attributs communs hérités. |
| Offre | id, titre, description, duree, secteur, datePublication, dateLimite, statut, visible, places, lieu, competences, dateDebut, dateFin. Référence obligatoire à l’entreprise. La durée est affichée en mois. |
| Candidature | id, dateCandidature, statut, cvFichier, cvNomOriginal, diplome. Références obligatoires à l’étudiant et à l’offre. Couple etudiant_id/offre_id unique. |

H2 persiste dans ./data/stageflow avec MODE=MySQL. Hibernate utilise ddl-auto=update et open-in-view=false. Le connecteur MySQL figure dans Maven. H2 est la configuration active observée. Des valeurs historiques nulles pour statut, visible et places sont interprétées comme OUVERTE, true et 1 dans le code concerné.

### Authentification, accès, exceptions et fichiers

- Les inscriptions publiques créent des comptes étudiants ou entreprises. Un compte administrateur est initialisé par configuration. BCrypt encode les mots de passe.
- JWT Bearer sans session serveur, durée configurée de 24 heures. Le filtre recharge le compte et vérifie son activation. Les actions métier vérifient les rôles et la propriété des ressources. La déconnexion est côté client.
- CORS autorise GET, POST, PUT, PATCH, DELETE et OPTIONS pour les origines locales configurées. Content-Disposition est exposé pour le téléchargement.
- L’enveloppe d’erreur est { status, error, message, fieldErrors }. Le gestionnaire couvre notamment validation DTO, JSON illisible, accès interdit, partie multipart ou CV manquant, dépassement multipart et exceptions de statut. Certaines règles de service renseignent seulement message.
- Les CV de candidature sont privés sous ./uploads/cv avec un nom généré. Le serveur contrôle le nom, l’extension, le contenu PDF/DOC/DOCX et la taille. La limite de 5 Mo s’applique aussi à la requête multipart entière. Le téléchargement renvoie le fichier en pièce jointe avec son nom original à l’étudiant concerné, à l’entreprise propriétaire ou à l’administrateur.

### Règles métier existantes

- Catalogue authentifié filtré sur les offres ouvertes, visibles et dont la date limite est valide. Recherche titre/description et secteur sans distinction de casse. Les dates limites historiques absentes sont tolérées.
- Détail d’une offre fermée ou masquée réservé à l’entreprise propriétaire et à l’admin, avec 404 pour les autres. Une offre expirée peut rester accessible en détail mais ne permet plus de déposer une candidature.
- Une offre exige titre, description, durée positive, secteur et date limite future. Fin de stage égale ou postérieure au début. Une date fournie est comparée à l’autre date enregistrée si celle-ci est conservée.
- L’entreprise propriétaire peut clôturer une offre. Une deuxième clôture donne 409. La suppression d’une offre avec candidatures donne 409. Le masquage admin est indépendant du statut.
- Une candidature par étudiant et par offre. Le dépôt échoue si l’offre est fermée, masquée ou expirée. L’état initial EN_ATTENTE permet une décision ACCEPTEE ou REFUSEE par l’entreprise propriétaire. Les places sont enregistrées. Le contrôle de capacité à l’acceptation reste à faire.
- Le blocage et la suppression d’un administrateur sont interdits. La suppression actuelle d’un étudiant ou d’une entreprise est physique, avec nettoyage des candidatures, des offres liées pour l’entreprise et des fichiers CV après commit.

### Endpoints REST actuels

Préfixe commun /api. Dates d’offre au format YYYY-MM-DD. Réponses JSON sauf fichier et 204. E désigne l’étudiant, P l’entreprise et A l’administrateur.

| Méthode et route | Accès | Entrée | Succès |
|---|---|---|---|
| POST /auth/register/etudiant | Public | JSON email, motDePasse, nom, prenom. telephone, filiere, niveau facultatifs côté API. Mot de passe de 8 caractères minimum. | 200 AuthResponse |
| POST /auth/register/entreprise | Public | JSON email, motDePasse, nomEntreprise. secteur, nomDirigeant, adresse, siteWeb facultatifs côté API. Mot de passe de 8 caractères minimum. | 200 AuthResponse |
| POST /auth/login | Public | JSON email, motDePasse | 200 AuthResponse |
| GET /offres | E, P, A | Query keyword, secteur facultatifs | 200 OffreResponse[] |
| GET /offres/{id} | E, P, A | ID offre | 200 OffreResponse selon les droits |
| POST /offres | P | JSON OffreRequest | 201 OffreResponse |
| PUT /offres/{id} | P propriétaire | JSON OffreRequest, champs de base obligatoires | 200 OffreResponse |
| DELETE /offres/{id} | P propriétaire | ID offre | 204 en l’absence de candidature |
| GET /entreprise/offres | P | Aucun corps | 200 EntrepriseOffreResponse[] |
| PATCH /entreprise/offres/{id}/cloturer | P propriétaire | Aucun corps | 200 OffreResponse |
| POST /offres/{offreId}/candidatures | E | Multipart cv requis, diplome texte facultatif | 201 CandidatureResponse |
| GET /etudiant/candidatures | E | Aucun corps | 200 CandidatureEtudiantResponse[] |
| GET /entreprise/candidatures | P | Query offreId facultative, propriétaire contrôlé | 200 CandidatureEntrepriseResponse[] |
| PUT /candidatures/{id}/accepter | P propriétaire de l’offre | Aucun corps | 200 CandidatureResponse |
| PUT /candidatures/{id}/refuser | P propriétaire de l’offre | Aucun corps | 200 CandidatureResponse |
| GET /candidatures/{id}/cv | E concerné, P propriétaire, A | ID candidature | 200 fichier avec Content-Type et Content-Disposition |
| GET /etudiant/profil | E | Aucun corps | 200 EtudiantProfilResponse |
| PUT /etudiant/profil | E | JSON nom et prenom requis. telephone, filiere, niveau facultatifs côté API. | 200 EtudiantProfilResponse |
| GET /admin/offres | A | Aucun corps | 200 AdminOffreResponse[] |
| PATCH /admin/offres/{id}/visibilite | A | Aucun corps | 200 AdminOffreResponse |
| GET /admin/etudiants | A | Aucun corps | 200 AdminEtudiantResponse[] |
| GET /admin/entreprises | A | Aucun corps | 200 AdminEntrepriseResponse[] |
| PUT /admin/utilisateurs/{id}/bloquer | A | Aucun corps | 200 AdminUtilisateurResponse |
| PUT /admin/utilisateurs/{id}/debloquer | A | Aucun corps | 200 AdminUtilisateurResponse |
| DELETE /admin/utilisateurs/{id} | A | Aucun corps | 204 |

AuthResponse contient token, role, id et email. OffreRequest contient titre, description, duree, secteur, dateLimite et, facultativement, places, lieu, competences, dateDebut, dateFin. OffreResponse ajoute id, datePublication, nomEntreprise, statut et visible. EntrepriseOffreResponse ajoute nombreCandidatures. AdminOffreResponse omet description et datePublication et inclut le compteur.

Les DTO de candidature partagent id, dateCandidature, statut, cvNomOriginal, aCv, offreId et offreTitre. La vue étudiant ajoute nomEntreprise. La vue entreprise ajoute diplome, etudiantNom, etudiantPrenom, etudiantFiliere, etudiantEmail et etudiantTelephone. Le DTO de création/décision regroupe ces champs avec nomEntreprise. EtudiantProfilResponse expose id, nom, prenom, email, telephone, filiere, niveau. Les DTO admin de comptes sont des résumés dédiés avec actif. AdminUtilisateurResponse expose id, email, role, actif, nom, prenom et nomEntreprise selon le compte.

Erreurs principales. 400 couvre la validation et l’indisponibilité d’une offre au dépôt, ainsi qu’une candidature déjà traitée lors d’une décision. 401 couvre l’authentification. 403 couvre l’accès interdit. 404 couvre une ressource absente ou un détail inaccessible. 409 couvre les conflits tels que l’e-mail déjà utilisé, le dépôt en double, la clôture répétée et la suppression d’une offre avec candidatures.

## 3. Architecture de votre frontend

src/main.jsx initialise l’application et App.jsx déclare les routes. src/pages contient les écrans, src/components les composants, src/context la session, src/routes les gardes, src/api les modules HTTP et src/styles le CSS. Vite utilise le port 5173 avec strictPort. VITE_API_URL configure le backend, avec http://localhost:8080 comme adresse de repli.

| Route | Page | Fonction |
|---|---|---|
| / | LandingPage | Accueil public et liens d’accès |
| /login | LoginPage | Connexion et redirection selon le rôle |
| /register | RegisterPage | Inscription étudiant ou entreprise |
| /etudiant | EtudiantHome | Redirection vers /etudiant/offres |
| /etudiant/offres | EtudiantOffresPage | Catalogue, recherche, secteur et cartes |
| /etudiant/offres/:id | OffreDetailPage | Détail, statut du dépôt, formulaire avec CV et état indisponible |
| /etudiant/candidatures | EtudiantCandidaturesPage | Suivi et téléchargement du CV |
| /etudiant/profil | EtudiantProfilPage | Affichage et édition du profil de base |
| /entreprise | EntrepriseHome | Redirection vers /entreprise/offres |
| /entreprise/offres | EntrepriseOffresPage | Liste, compteurs, édition, clôture et suppression |
| /entreprise/offres/nouvelle | OffreFormPage | Création |
| /entreprise/offres/:id/modifier | OffreFormPage | Modification |
| /entreprise/candidatures | EntrepriseCandidaturesPage | Filtre offreId, décisions et CV |
| /admin | AdminHome | Compteurs, onglets comptes, recherche et actions |
| /admin/offres | AdminOffresPage | Recherche, tableau et visibilité. Fichier local non suivi lors de l’analyse. |
| * | NotFoundPage | Route introuvable |

AuthContext restaure la session dans localStorage. ProtectedRoute contrôle l’accès aux routes par rôle. axiosClient ajoute le JWT et gère les retours 401 et certains blocages détectés. Les modules authApi, offresApi, candidaturesApi, profilApi et adminApi portent les appels. responseGuards vérifie les réponses, apiError extrait les messages/erreurs de champs et le téléchargement passe par un Blob.

Réutiliser AppLayout, Navbar, AuthCard, OfferCard, ConfirmationModal, StatutBadge, UserStatusBadge, BackendError, LoadingMessage, ErrorBoundary et, pour l’accueil, LandingNavbar, LandingFooter et LandingIcon.

| Formulaire | Validations et comportement |
|---|---|
| Inscription et connexion | Types HTML e-mail/mot de passe, champs conditionnels selon rôle. L’inscription exige côté écran certains champs que l’API accepte comme facultatifs. |
| Profil | L’UI exige nom, prénom, téléphone et filière. L’API exige nom et prénom. Niveau facultatif. E-mail en lecture seule. |
| Offre | Champs de base, durée et places positives, dates cohérentes même si l’une est conservée. Gestion des erreurs par champ selon le serveur. |
| Candidature | CV requis, contrôles de format, taille et fichier vide. Le formulaire actuel envoie le CV. L’API accepte aussi diplome comme texte facultatif. |
| Actions | Confirmations pour la clôture ou la suppression d’offre, le refus et certaines actions admin. Visibilité admin par bascule directe avec état de traitement. |

## 4. Design de votre application

Design déduit des fichiers JSX et CSS. Le rendu n’a pas été contrôlé dans un navigateur pour cette analyse.

| Élément | Conventions relevées |
|---|---|
| Palette | Primaire #3A8DFF, survol #2679EB, liens #287FE8, texte #1F2937, secondaire #64748B, fond #F8FBFF, surface #FFFFFF, bordure #E5EDF7 et champs #C9E1FF. |
| Statuts | Succès #247A45, erreur #B42318, danger #C2413A. En attente fond #FFF4DF et texte #A75B00. Ouvert, visible, accepté et actif sur #E8F7ED. Fermé, masqué ou inconnu sur #EEF2F6. Refusé et bloqué sur #FFEDED. |
| Accueil | Texte #172B4D, secondaire #65758B, bleu pâle #EDF5FF. CTA en dégradé #3184F5, #4C9BFF et #3888F1. Illustration CSS et icônes. |
| Typographie | Inter 400/500/600/700, avec Arial en repli. Titres internes 27–34 px, corps 13–15 px, badges et en-têtes 12 px. Titre d’accueil 40–63 px. |
| Navigation | Navbar horizontale blanche de 76 px sur grand écran. Logo à gauche, navigation au centre, compte et déconnexion à droite. Sur petit écran, liens sur une deuxième ligne défilante. Le layout examiné repose sur la navbar. |
| Tableaux de bord et cartes | Les rôles étudiant et entreprise arrivent sur les offres. Administration avec compteurs, onglets, recherche et tableaux. Cartes d’offre à fond blanc, bordure fine, ombre légère, secteur en pastille et lien de détail en bas. La bande de statistiques publique appartient au contenu de l’accueil. |
| Tableaux | .table-wrap, .offers-table, .applications-table, .admin-table. En-têtes #F6F9FD, séparateurs #EDF1F6, défilement horizontal, actions compactes. |
| Boutons et formulaires | Primaire plein bleu, secondaire blanc bordé, danger rouge. Hauteurs habituelles 46 px, 42 px et 44 px pour les champs. Rayons 8 px pour champs, 13 px pour cartes, 999 px pour badges. Focus bleu et erreurs près des champs. |
| Modales | Fond assombri fixe, carte blanche centrée jusqu’à 440 px, rôle dialog, titre, message, erreur et actions. ConfirmationModal est réutilisable. Des variantes locales existent pour le refus et la suppression d’offre. |
| Animations et responsive | Landing fade-up, délais, transitions et prefers-reduced-motion. Seuils accueil 980/760/480 px. Espaces connectés 920/620 px et inscription 520 px. Grille offres 3, puis 2, puis 1 colonne. |

Fichiers à réutiliser dans StageFlow FE. src/styles/tokens.css pour les variables. components.css pour boutons, cartes, champs, tableaux, badges et modales. global.css pour le layout et les écrans. landing.css reste propre à l’accueil. Pour les nouveaux écrans, reprendre .content-section, .page-heading, .page-heading-row, .form-field et les composants actuels. Le code référence --space-12 dans le padding de .content-section sans définition visible dans les tokens examinés. La classe .offer-competences n’a pas de règle dédiée observée.

## 5. Analyse fonctionnelle du projet de l’ami

L’ami utilise une session Laravel avec Sanctum, cookies et CSRF. Les contrôleurs filtrent les rôles et l’état actif. Le frontend contient /, /login, /register, /home, /Home, /etudiant, /entreprise et /admin. Les parcours privés sont organisés en onglets. La référence fonctionnelle provient de routes/api.php, des contrôleurs sous app/Http/Controllers/Api, d’app/Models, des migrations, du job d’e-mail, des tests et des pages React.

| Parcours | Fonctions et validations observées |
|---|---|
| Inscription et connexion | Nom, e-mail unique, mot de passe confirmé et rôle. Étudiant avec student_id unique et program. Entreprise avec company_name et position. Connexion avec option de mémorisation et récupération du compte courant. |
| Catalogue | Offres ouvertes et visibles, entreprise et indicateur deja_postule. Recherche textuelle côté client. |
| Candidature | Motivation de 20 à 3 000 caractères et identité obligatoire. Prénom, nom, CNE, CNI, diplômes, province, ville, date et lieu de naissance. PDF facultatif de 10 Mo maximum. Contrôle d’offre disponible et unicité étudiant/offre. Identité enregistrée au profil et motivation sur la candidature. |
| Profil et historique | Coordonnées, formation et identité modifiables. CNE/CNI uniques, champs d’identité enrichis facultatifs à l’édition du profil. CV de profil PDF privé, remplacé et téléchargé par l’étudiant. Historique de stages terminés et évaluation. |
| Offres entreprise | Titre et description requis. Places 1–1 000. Durée facultative 1–120 mois. Lieu, compétences et dates de stage facultatifs. Modification partielle, clôture et compteur. |
| Décisions entreprise | Propriétaire uniquement, depuis EN_ATTENTE. À l’acceptation, contrôle de l’offre ouverte et de la capacité. Téléchargement du CV de candidature avec repli sur le CV de profil. |
| Fin de stage | Liste des stages en cours, fin avec note entière de 0 à 20, commentaire facultatif jusqu’à 5 000 caractères. Une évaluation par candidature. |
| Administration | Étudiants, dossiers et évaluations, offres, visibilité et liste unifiée des comptes, incluant les comptes supprimés logiquement. Modification d’e-mail, mot de passe avec confirmation si fourni, suspension et suppression avec protection du propre compte admin. |
| Conventions et e-mails | Dépôt ou remplacement d’un PDF officiel privé partagé, 10 Mo maximum. Consultation admin, confirmation, téléchargement entreprise et relance. Envoi asynchrone avec pièce jointe à l’étudiant et copie à l’entreprise. États EN_ATTENTE, ENVOYE et ECHEC. |

La référence limite CNE/CNI à 50 caractères, diplômes à 5 000, province, ville et lieu de naissance à 255, et interdit la naissance future. CNE est vérifié par rapport au profil et à l’identifiant étudiant du compte. Le modèle relie User à Etudiant ou Entreprise, Entreprise à Offre, Offre et Etudiant à Candidature. Evaluation est unique par candidature. ConventionDocument représente le PDF courant. Candidature conserve des dates de stage, une référence de convention et l’état d’envoi. La suppression logique du compte préserve ses relations. SQLite est la valeur par défaut versionnée et le README décrit MySQL. La commande Artisan de promotion admin est déclarée dans routes/console.php.

Points importants à la reprise.

- Chez l’ami, l’acceptation demandée écrit directement EN_COURS. La confirmation admin exige encore ACCEPTEE et peut donc devenir inaccessible pour le parcours entreprise. StageFlow prévoit une séquence unique EN_ATTENTE → ACCEPTEE → EN_COURS et l’e-mail lors de la confirmation admin.
- Le statut de fin est TERMINE chez l’ami et TERMINEE dans la feuille de route StageFlow.
- Le téléchargement de convention chez l’ami prend le fichier officiel courant dès ACCEPTEE. StageFlow prévoit l’accès de l’étudiant et de l’entreprise concernés dès EN_COURS. Le remplacement du PDF de référence peut supprimer un fichier encore référencé par un job ou une candidature.
- Les routes Laravel Breeze de récupération de mot de passe et de vérification e-mail existent. La feuille de route les exclut du périmètre StageFlow. Le design de l’ami reste hors du périmètre visuel.
- Les tests de référence incluent EtudiantWorkflowTest, EntrepriseWorkflowTest, AdminWorkflowTest et des tests d’authentification. Ils ont été lus. Leur exécution n’a pas été vérifiée.

## 6. Comparaison

| Fonctionnalité | Ami | StageFlow actuel | État | Backend nécessaire | Frontend nécessaire | Phase |
|---|---|---|---|---|---|---|
| Authentification | Session Sanctum | JWT, formulaires séparés et garde de routes | Différente | Conserver les contrats | Conserver AuthContext et écrans | Socle |
| Recherche d’offres | Recherche client | Mot-clé et secteur serveur | Complète | Aucun ajout requis | Aucun ajout requis | Socle/R1 |
| Cycle d’une offre | Création, édition, clôture | Création, édition, clôture et suppression sous condition | Différente | Préserver historique et propriété | Préserver modales et 409 | R1 |
| Visibilité | Bascule admin | Bascule indépendante du statut | Complète dans le code | Vérifier permissions et données anciennes | Valider la page admin | R1 |
| Détails d’offre | Places, durée, lieu, compétences, dates | Champs R2 et données annoncées par les DTO | Complète sur le contrat R2 | Vérifier persistance | Vérifier édition, champs vides et tableaux | R2 |
| Capacité | Contrôle transactionnel | Places enregistrées, pas de contrôle à l’acceptation | Partielle | Comptage et verrou | Afficher le refus pour capacité atteinte | R6 proposé |
| Unicité de dépôt | Couple étudiant-offre unique | Même contrainte | Complète | Préserver 409 et vie du fichier | Préserver l’état déjà postulé | Socle/R3 |
| Motivation | Requise 20–3 000 | Absente | Absente | Persister, valider et exposer | Champ et vues autorisées | R3 |
| Identité | Profil et dépôt enrichis | Profil de base | Partielle | Colonnes, unicité et DTO | Étendre profil et dépôt | R3 |
| CV de profil | PDF privé | Absent | Absente | Stockage et accès privé | Actions de profil | R4 |
| CV par candidature | PDF facultatif, repli profil | PDF/DOC/DOCX obligatoire, téléchargement existant | Partielle | Rendre facultatif sous condition et résoudre le fichier | Expliquer le choix et conserver les téléchargements | R5 |
| Cycle stage | Acceptation vers EN_COURS | EN_ATTENTE, ACCEPTEE, REFUSEE | Partielle | Transitions et confirmation | Badges et vues | R6 |
| Évaluation | Note et commentaire | Absente | Absente | Entité unique et fin transactionnelle | Formulaire et restitution | R7 |
| Admin comptes | Liste et identifiants, soft delete | Listes distinctes, blocage et suppression physique | Partielle | Liste et édition | Formulaire admin | R8 |
| Convention | PDF courant et accès entreprise | Absente | Absente | Dépôt, contrôle de confirmation et téléchargement | Vues et actions par rôle | R9 |
| E-mail | Queue, statut et relance | Absent | Absente | Envoi asynchrone et état | Affichage et relance | R10 |
| Parcours complet | Documentation et tests Laravel | Contrats R1/R2 et Postman | Partielle | Contrats et vérification transversale | Harmonisation des écrans | R11 |

## 7. R1 — Clôture et visibilité des offres

**Objectif.** Retirer les offres du catalogue et arrêter les dépôts en conservant les candidatures. Séparer la clôture entreprise de la visibilité admin.

**Backend.** Le commit local fbe7ea7 R1 suit b56fa61 Initial commit. Il crée StatutOffre, OffreService, AdminOffreResponse et OffreServiceTest. Il modifie Offre, OffreRepository, OffreController, AdminController, CandidatureService, SecurityConfig, ApiExceptionHandler, OffreResponse, EntrepriseOffreResponse, CandidatureServiceTest et Postman. Les documents de reprise font partie du commit. Le fichier H2 est également concerné.

**Base et API.** Statut et visibilité acceptent les anciennes lignes. Les nouvelles routes sont PATCH /api/entreprise/offres/{id}/cloturer, GET /api/admin/offres et PATCH /api/admin/offres/{id}/visibilite. Le catalogue, le détail, les opérations d’offre et le dépôt appliquent les nouveaux champs et règles. Une suppression d’offre avec candidatures guide l’entreprise vers la clôture via une erreur 409.

**Frontend.** Les modifications locales ajoutent la route et le lien /admin/offres, AdminOffresPage.jsx, les appels dans offresApi.js, les badges, la confirmation de clôture, le traitement du 409 de suppression et l’état d’offre indisponible. AdminOffresPage.jsx est non suivi au moment de l’analyse. Il doit être inclus dans la même livraison que l’import d’App.jsx.

**Tests et état.** Les tests Java couvrent clôture, répétition, visibilité, valeurs historiques, suppression avec candidatures et refus de postuler à une offre clôturée. Postman comporte des scénarios associés. Le test unitaire du catalogue simule le repository. Le filtre exécuté en H2, les accès croisés, les liens historiques et la concurrence entre clôture et dépôt restent à vérifier de bout en bout. Le traitement d’une candidature en attente après clôture reste autorisé dans le code inspecté. La politique d’acceptation sur offre clôturée doit être fixée avec R6. Le périmètre principal de R1 est présent dans les sources.

## 8. R2 — Offres enrichies : places, lieu, compétences, dates de stage

**Objectif.** Ajouter places, lieu, competences, dateDebut et dateFin sous les routes existantes, en préservant les anciennes données.

**Backend local.** Modifications dans Offre, OffreRequest, OffreResponse, EntrepriseOffreResponse, AdminOffreResponse, OffreController, OffreService, ApiExceptionHandler, OffreServiceTest, docs/API-REPRISE.md, la collection Postman et le fichier H2. Les anciennes lignes ont places=1 en lecture effective. Les autres champs restent nullables. L’omission d’un champ enrichi conserve sa valeur en modification. La validation des dates se fait sur les valeurs effectives. Les projections de liste, détail, création, édition, clôture et visibilité incluent les champs R2.

**Frontend local.** OffreFormPage saisit les cinq champs. OfferCard et OffreDetailPage affichent les détails étudiants. EntrepriseOffresPage et AdminOffresPage affichent les places, le lieu et la période. Les compétences sont visibles à l’édition et dans le détail étudiant. Les tableaux entreprise et admin n’ont pas de colonne de compétences.

**Tests existants.** Cinq tests unitaires supplémentaires couvrent la valeur par défaut, l’écriture des détails, la mise à jour partielle cohérente et le rejet de places ou de dates invalides. Postman vérifie la présence des nouveaux champs et propose un scénario de dates incohérentes. Les rapports Surefire existants du 15 décembre 2026 totalisent 27 tests, zéro échec et zéro erreur, dont 10 tests d’offres et 9 de candidatures. Il s’agit d’une exécution antérieure enregistrée.

**Écarts à vérifier.**

- En édition, le frontend omet un lieu ou des compétences vidés, ce qui conserve leur ancienne valeur. Le backend peut effacer ces deux chaînes si une chaîne vide lui est explicitement passée. Les dates nulles ou omises conservent leur ancienne valeur.
- L’erreur serveur d’ordre des dates remonte comme message général. La validation client l’associe à dateFin.
- description et competences sont limitées à 5 000 caractères en base. La limite équivalente n’a pas été relevée dans le DTO et le formulaire.
- Le nombre de places est descriptif à ce stade. La feuille de route impose le contrôle à l’acceptation. Ce rapport rattache sa réalisation à R6.
- Le code R2 est présent. Il faut encore valider sa livraison, le navigateur et l’évolution d’une copie de base H2 historique avant de conclure à un parcours entièrement testé.

## 9. Feuille de route des phases restantes

Numéros, titres et ordre repris de docs/ROADMAP-REPRISE.md. Les routes et découpages qui suivent sont proposés quand la feuille de route ne les fixe pas. Pour chaque phase, le backend passe en premier avec ses tests, Postman et docs/API-REPRISE.md, puis le frontend consomme le contrat stabilisé.

### R3 Motivation et identité de l'étudiant

- **Règles.** Motivation de 20 à 3 000 caractères sur Candidature. Identité sur Etudiant avec cne, cni, diplomes, province, ville, dateNaissance et lieuNaissance. CNE/CNI uniques. Conserver les valeurs omises.
- **Backend et données.** Étendre Etudiant, Candidature, EtudiantRepository, EtudiantProfilService, CandidatureService, CandidatureController et DTO. Colonnes nullables pour les anciens dossiers avec unicité CNE/CNI. Routes existantes GET/PUT /api/etudiant/profil et POST /api/offres/{offreId}/candidatures. Étendre les lectures selon les droits.
- **Frontend.** EtudiantProfilPage, OffreDetailPage, profilApi, candidaturesApi et vues de suivi. Réutiliser les formulaires existants.
- **Validation et risques.** CV toujours obligatoire. Tester les bornes de motivation, les doublons, la mise à jour de son propre identifiant, l’omission d’un champ, les anciens profils, les dépôts sur offre fermée ou masquée, les accès croisés et la cohérence du fichier, du profil et du dépôt en cas d’échec.

### R4 CV de profil de l'étudiant

- **Règles.** CV de profil privé et distinct du CV de candidature. Formats PDF, DOC, DOCX.
- **Backend et données.** Métadonnées nullables sur Etudiant, services de profil et de stockage, réponse de profil, POST multipart et GET fichier proposés sur /api/etudiant/profil/cv. Lecture directe par le titulaire.
- **Frontend.** EtudiantProfilPage et profilApi affichent présence, dépôt, remplacement, téléchargement et erreurs.
- **Validation et risques.** S’appuie sur R3 et prépare R5. Tester absence, format et taille, propriétaire, remplacement réussi ou échoué et suppression du compte. Conserver l’ancien fichier jusqu’au succès de l’écriture.

### R5 CV par candidature et téléchargement par l'entreprise

- **Règles.** Joindre un CV est facultatif si l’étudiant a un CV de profil. Le CV de candidature est prioritaire. En l’absence des deux, le dépôt échoue.
- **Backend et données.** Adapter la partie multipart, CandidatureService, CvStorageService et les DTO de présence/nom. Conserver le POST dépôt et GET /api/candidatures/{id}/cv. Décider si le repli est résolu au téléchargement ou si la candidature conserve le CV au moment du dépôt.
- **Frontend.** OffreDetailPage et candidaturesApi expliquent l’origine du CV. Les vues entreprise et étudiant gardent le téléchargement.
- **Validation et risques.** Dépend de R4 et préserve R3. Tester les deux sources, leur priorité, l’absence, le remplacement du profil, les anciens dossiers et l’accès par une autre entreprise. Adapter le gestionnaire de CV manquant.

### R6 Cycle de stage : EN_COURS et TERMINEE, confirmation admin

- **Règles.** EN_ATTENTE → ACCEPTEE ou REFUSEE par l’entreprise. ACCEPTEE → EN_COURS par l’admin. EN_COURS → TERMINEE avec évaluation en R7. Compter ACCEPTEE, EN_COURS et TERMINEE pour la capacité.
- **Backend et données.** Étendre l’enum, les DTO, CandidatureService, CandidatureRepository et la vue admin. Vérifier les contraintes SQL de l’enum. Protéger transactionnellement la dernière place. Conserver accepter/refuser et fixer une route de confirmation admin et une vue de stages en cours.
- **Frontend.** StatutBadge, suivi étudiant, espace entreprise et vue admin de confirmation. Présenter le refus de capacité.
- **Validation et risques.** Dépend des places R2. La fin dépend de R7 et le prérequis PDF de R9. Fixer l’exposition de la confirmation durant R6–R8 en tenant compte du document exigé ensuite. Tester les décisions concurrentes, permissions, répétitions, anciens statuts, offre clôturée et réduction des places sous le nombre attribué.

### R7 Évaluation de fin de stage

- **Règles.** Seule l’entreprise propriétaire termine un stage EN_COURS. Une évaluation, note 0–20, commentaire facultatif. Fixer explicitement si la note est entière comme chez l’ami.
- **Backend et données.** Evaluation avec lien unique vers la candidature, repository et DTO. Enregistrer l’évaluation et TERMINEE dans une transaction. Proposition POST /api/entreprise/candidatures/{id}/terminer. Étendre les lectures autorisées.
- **Frontend.** Formulaire entreprise puis restitution dans le suivi étudiant et les vues autorisées.
- **Validation et risques.** Dépend de R6. Tester note 0, 20, hors bornes, commentaire absent, double soumission, autre entreprise et stage non démarré. L’état et l’évaluation doivent rester cohérents.

### R8 Admin enrichi : liste des utilisateurs, modification de l'e-mail et du mot de passe

- **Règles.** Liste unifiée, e-mail modifiable et mot de passe facultatif. Unicité de l’e-mail et encodage BCrypt. La suppression logique est une décision distincte.
- **Backend et données.** AdminController, AdminService, UtilisateurRepository et DTO. Routes proposées GET /api/admin/utilisateurs et PUT /api/admin/utilisateurs/{id}. Le modèle actuel suffit pour les identifiants.
- **Frontend.** AdminHome et adminApi avec liste, formulaire, erreurs et état de traitement.
- **Validation et risques.** Tester admin seul, conflit d’e-mail, mot de passe absent, anciens et nouveaux identifiants. Vérifier les sessions, car l’e-mail identifie le compte dans le JWT. Fixer l’effet du changement de mot de passe sur les JWT déjà délivrés.

### R9 Convention officielle : dépôt, téléchargement, exigée pour confirmer

- **Règles.** L’admin dépose le PDF officiel. La confirmation exige un PDF valide. Téléchargement pour l’étudiant et l’entreprise concernés en EN_COURS ou TERMINEE.
- **Backend et données.** Métadonnées du document courant et référence stable au document utilisé. Routes proposées GET/POST /api/admin/convention-document et GET /api/candidatures/{id}/convention. Raccorder l’exigence à la confirmation de R6 et définir la taille.
- **Frontend.** Dépôt et disponibilité admin, téléchargement dans les espaces autorisés.
- **Validation et risques.** Dépend de R6, prépare R10. Tester mauvais fichier, confirmation sans document, accès avant EN_COURS et tiers, remplacement et fichier référencé par un stage ou un envoi.

### R10 E-mail de convention avec relance

- **Règles.** Envoi asynchrone à la confirmation admin, états EN_ATTENTE, ENVOYE et ECHEC, relance admin. SMTP configurable et mode journal sans SMTP. La copie à l’entreprise, présente chez l’ami, reste à confirmer.
- **Backend et données.** État d’envoi sur candidature, service asynchrone après commit, suivi et relance. Proposition POST /api/admin/conventions/{id}/relancer. État dans les DTO admin.
- **Frontend.** Badge d’envoi et action relancer visible en échec.
- **Validation et risques.** Dépend de R6 et R9. Tester bon destinataire, fichier joint, échec, relance, répétition et redémarrage. Un échec d’envoi laisse le stage confirmé.

### R11 Finition : harmonisation, README, parcours complet

- **Objectif.** Harmoniser contrats, messages, parcours et documentation.
- **Backend et données.** Finaliser README, docs/API-REPRISE.md, Postman et tests de parcours. Vérifier une évolution depuis une base H2 antérieure.
- **Frontend.** Vérifier les écrans par rôle, états vides, erreurs, fichiers, actions et responsive.
- **Validation et risques.** Dépend de R3 à R10. Tester publication, dépôt, décision, confirmation, convention, e-mail, fin et évaluation. Couvrir aussi compte bloqué, offre masquée, ancien dossier et accès inter-rôles. Vérifier une copie propre des deux dépôts, notamment les fichiers référencés par les imports.

## 10. Prochaine phase à développer — cadrage R3

Décisions acquises. La motivation appartient à la candidature, l’identité au profil, CNE et CNI sont uniques, les anciennes données restent lisibles et les champs omis ne doivent pas effacer l’existant. Le CV de candidature reste obligatoire. Le champ historique diplome est porté par Candidature. Le futur diplomes décrit le profil étudiant.

### Contrat commun proposé

| Opération | Contrat à valider |
|---|---|
| GET /api/etudiant/profil | 200 avec les champs existants et cne, cni, diplomes, province, ville, dateNaissance, lieuNaissance. Valeurs historiques absentes représentées par null. |
| PUT /api/etudiant/profil | JSON existant enrichi. Champs d’identité facultatifs en édition du profil, date ISO YYYY-MM-DD. Omission = conservation. Définir le comportement de null et d’une chaîne vide. |
| POST /api/offres/{offreId}/candidatures | Multipart cv requis, diplome facultatif, motivation requise. Proposition d’ajouter les champs d’identité dans le même multipart, préremplis depuis le profil. Valider l’identité effective et enregistrer les modifications du profil avec le dépôt dans la même opération métier. |
| Lectures ciblées | Ajouter la motivation aux DTO utiles. Si l’entreprise doit voir l’identité, la fournir dans une projection scoped aux candidatures de ses offres. Les DTO catalogue et détail restent des vues d’offre. |
| Erreurs | Enveloppe actuelle et noms de champs camelCase. Proposition 400 avec fieldErrors pour validation et 409 avec conflits d’identité et de candidature distinguables par champ ou message. |

L’application de l’ami exige l’identité complète au dépôt et accepte une complétion progressive du profil. La feuille de route StageFlow ne fixe pas exactement les champs obligatoires au dépôt ni leur transport. Le rapport propose de reprendre la saisie d’identité au dépôt, préremplie et modifiable. Les limites de longueur de la référence et la date de naissance non future sont à confirmer pour l’API StageFlow. Préciser aussi la casse et les espaces pour CNE/CNI, le comportement d’effacement et les champs d’identité requis dans les espaces entreprise et admin.

### Prompt backend à préparer pour Codex dans IntelliJ

Travailler dans StageFlow avec le contrat R1/R2 et les changements locaux comme point de départ. Demander les DTO étendus, la validation de motivation, les colonnes nullables, l’unicité CNE/CNI, le traitement explicite des conflits et des projections ciblées. Couvrir la cohérence de la candidature, du profil et du fichier si l’opération échoue. Préserver le CV multipart, l’authentification et les règles de disponibilité. Livrer les tests ciblés, Postman et le contrat R3 avec exemples d’entrées et d’erreurs.

### Prompt frontend à préparer pour Codex dans VS Code

Travailler dans StageFlow FE à partir du contrat R3 validé. Étendre EtudiantProfilPage et OffreDetailPage, préremplir l’identité, ajouter la motivation, envoyer les parties multipart convenues, rendre fieldErrors près des champs et conserver les gardes, le CV requis et les états de traitement. Étendre les vues de suivi selon leur DTO. Vérifier profils anciens ou incomplets, doublon d’identité, candidature déjà envoyée et affichage mobile/desktop.

**Ordre.** Stabiliser R1/R2 et inclure les fichiers frontend requis. Figer le contrat commun R3, réaliser et vérifier le backend, puis intégrer le frontend. Les deux prompts seront autonomes et partageront les noms de champs, formats, statuts d’erreur, accès et scénarios de test.

## 11. Contraintes à respecter

- Reprendre les fonctionnalités de l’ami dans l’architecture Spring Boot et React existante. Conserver l’identité visuelle, les styles et les composants de StageFlow.
- Préserver les parcours actuels, les contrats consommés entre les deux dépôts et les données H2 historiques. Documenter les changements de contrat et les effets sur les anciennes lignes.
- Vérifier côté backend le rôle et la propriété de la ressource. Les données sensibles, évaluations, CV et conventions sont réservés aux acteurs autorisés.
- Réutiliser les services, DTO, modules Axios, gardes, composants, styles et validations existants. Limiter les changements au périmètre de chaque phase.
- Garder l’interface et les messages utilisateurs en français. Enregistrer les fichiers texte en UTF-8 sans BOM.
- Suivre la numérotation R3–R11. Pour chaque phase, vérifier la correspondance entre DTO, écran, client HTTP, documentation et collection Postman.

## 12. Message final destiné à ChatGPT

Tu m’accompagnes sur StageFlow, mon application de gestion des stages. Mon backend est dans StageFlow sous Spring Boot, Java, JWT et H2. Mon frontend est dans StageFlow FE sous React, Vite, Axios et CSS. L’application Laravel et React de mon ami est notre référence pour les fonctionnalités, les parcours et les validations. Utilise mon application pour le design, les composants, l’architecture et les contrats.

Prends docs/ROADMAP-REPRISE.md comme référence d’ordre et docs/API-REPRISE.md pour les contrats existants. R1 couvre la clôture et la visibilité des offres, avec un commit backend local. R2 enrichit les offres avec les places, le lieu, les compétences et les dates. Elle existe dans les modifications locales du backend. Les adaptations R1/R2 du frontend sont locales et AdminOffresPage.jsx doit être incluse dans leur livraison. Les rapports de tests relevés sont historiques. Les écarts restant à vérifier figurent dans les sections 7 et 8.

La prochaine étape est R3. La motivation se stocke sur la candidature et l’identité enrichie sur le profil. CNE et CNI sont uniques. Les valeurs historiques et les champs omis restent compatibles. Le CV de candidature est obligatoire jusqu’à l’évolution prévue avec le CV de profil. Confirme les choix de contrat signalés en section 10 avant d’écrire les prompts.

Quand je te le demanderai, prépare deux prompts d’implémentation autonomes et compatibles. Le premier est pour Codex dans IntelliJ, dans le dépôt backend. Le second est pour Codex dans VS Code, dans le dépôt frontend. Donne à chacun le périmètre exact, les fichiers plausibles, les contrats, les autorisations, les règles métier, les tests et les critères de validation. Le backend produit le contrat et le frontend le consomme en préservant le design actuel. Distingue toujours le comportement observé, les décisions de la feuille de route et les propositions.
