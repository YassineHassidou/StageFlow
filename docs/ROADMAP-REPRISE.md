# Feuille de route : reprise des fonctionnalités du projet de l'ami

Référence d'analyse : docs/COMPARAISON-AMI.md. Le projet de l'ami est en Laravel : on reprend les FONCTIONNALITÉS, jamais son code ni son interface.

## Règles générales
- Backend : Spring Boot actuel, JWT, rôles ETUDIANT / ENTREPRISE / ADMIN, DTO uniquement, erreurs JSON { status, error, message, fieldErrors } avec messages en français.
- CORS : les méthodes GET, POST, PUT, PATCH, DELETE et OPTIONS sont autorisées.
- Frontend : React actuel (Axios, ProtectedRoute, styles et composants existants). Aucun CSS ni composant copié de l'ami.
- Données existantes dans H2 : ne jamais casser (colonnes nullables ou valeurs par défaut).
- Fichiers privés (CV, convention) : jamais publics, accès contrôlé par rôle et propriétaire.
- Données sensibles (CNE, CNI, naissance, CV, évaluations) : visibles seulement par l'étudiant concerné, l'entreprise propriétaire de l'offre concernée et l'admin.
- Chaque phase : backend d'abord (tests inclus, Postman mis à jour, contrat ajouté dans docs/API-REPRISE.md), puis frontend.

## Décisions métier
- Workflow unique d'une candidature : EN_ATTENTE -> ACCEPTEE ou REFUSEE (entreprise) ; ACCEPTEE -> EN_COURS (confirmation de l'admin) ; EN_COURS -> TERMINEE (entreprise, avec évaluation). Aucune autre transition.
- Offre : on garde secteur, duree, dateLimite, datePublication ; on ajoute statut (OUVERTE/FERMEE), visible, places (>= 1), lieu, competences, dateDebut, dateFin (dateFin >= dateDebut, y compris en mise à jour partielle).
- Une acceptation ne doit jamais dépasser le nombre de places (transaction, comptage des candidatures ACCEPTEE + EN_COURS + TERMINEE).
- Étudiant : on ajoute cne, cni (uniques), diplomes, province, ville, dateNaissance, lieuNaissance et un CV de profil privé. Les champs vides restent vides (ne pas effacer une valeur absente de la requête).
- Candidature : motivation (20 à 3000 caractères), CV propre à la candidature facultatif si l'étudiant a un CV de profil, sinon obligatoire. Formats PDF, DOC, DOCX.
- Évaluation : une par candidature, note 0 à 20, commentaire facultatif.
- Convention : un document PDF officiel unique déposé par l'admin ; la confirmation admin (ACCEPTEE -> EN_COURS) exige ce document ; entreprise et étudiant concernés peuvent la télécharger une fois EN_COURS ou TERMINEE.
- E-mail de convention : envoyé à l'étudiant à la confirmation, de façon asynchrone, avec statut EN_ATTENTE / ENVOYE / ECHEC sur la candidature et relance par l'admin. Configuration SMTP par variables d'environnement avec une valeur de développement sûre (mode journal si aucun SMTP).
- Ne pas reprendre : routes de réinitialisation de mot de passe et de vérification d'e-mail, écrans monolithiques, filtrage uniquement côté client pour les listes sensibles.

## Phases
- R1 Clôture et visibilité des offres
- R2 Offres enrichies : places, lieu, compétences, dates de stage
- R3 Motivation et identité de l'étudiant
- R4 CV de profil de l'étudiant
- R5 CV par candidature et téléchargement par l'entreprise
- R6 Cycle de stage : EN_COURS et TERMINEE, confirmation admin
- R7 Évaluation de fin de stage
- R8 Admin enrichi : liste des utilisateurs, modification de l'e-mail et du mot de passe
- R9 Convention officielle : dépôt, téléchargement, exigée pour confirmer
- R10 E-mail de convention avec relance
- R11 Finition : harmonisation, README, parcours complet
