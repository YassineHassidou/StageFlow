# Matrice des actions React et des routes Spring

Les chemins partent de `/api`. E désigne l’étudiant, C l’entreprise et A l’admin, toujours actifs. Authentification Bearer hors inscription et connexion. Les pages se trouvent dans `StageFlow FE/src/pages`. Les modules de transport sont dans `src/api`. Les [schémas et exemples complets](../API-REPRISE.md) font référence pour les champs optionnels, contraintes et erreurs.

Toutes les actions ci-dessous sont couvertes par les scénarios navigateur de R11 ou les tests HTTP du backend. Le détail des appels réels du navigateur figure dans les fichiers de preuve. Les téléchargements utilisent des blobs, les dates civiles restent locales au calendrier et les dates-heures du serveur sont sans suffixe UTC.

| Page ou composant | Rôle | Méthode et chemin | Entrée | Résultat et traitement |
|---|---|---|---|---|
| RegisterPage | Public | POST /auth/register/etudiant | JSON email, motDePasse, nom, prenom, telephone, filiere, niveau | 200 session, ouverture des offres |
| RegisterPage | Public | POST /auth/register/entreprise | JSON email, motDePasse, nomEntreprise, secteur, nomDirigeant, adresse, siteWeb | 200 session, liste des offres propres |
| LoginPage | Public | POST /auth/login | JSON email et motDePasse | 200 token, role, id, email. Redirection par rôle |
| Navbar | E C A | Déconnexion locale | Aucun appel HTTP | Effacement session et jeton, sortie des autres onglets |
| EtudiantProfilPage | E | GET /etudiant/profil | Aucun | 200 identité, coordonnées, diplômes et métadonnées CV |
| EtudiantProfilPage | E | PUT /etudiant/profil | JSON nom, prenom, telephone, filiere, niveau et changements d’identité | 200 profil actualisé, 409 CNE/CNI |
| ProfilCvSection | E | POST /etudiant/profil/cv | multipart cv, PDF/DOC/DOCX ≤ 5 Mio | 200 profil, nom et indicateur aCvProfil |
| ProfilCvSection | E | GET /etudiant/profil/cv | Aucun | 200 fichier ou 404 |
| EtudiantOffresPage | E C A | GET /offres | keyword et secteur facultatifs | 200 catalogue visible et ouvert |
| OffreDetailPage, OffreFormPage | E C A | GET /offres/{id} | id offre | 200 détail et capacités, 404 si inaccessible |
| EntrepriseOffresPage | C | GET /entreprise/offres | Aucun | 200 liste propre, compteurs, statut, visibilité |
| OffreFormPage | C | POST /offres | JSON offre | 201 offre, retour liste |
| OffreFormPage | C propriétaire | PUT /offres/{id} | JSON offre | 200 offre, 409 capacité insuffisante |
| EntrepriseOffresPage | C propriétaire | PATCH /entreprise/offres/{id}/cloturer | Sans corps | 200 FERMEE ou 409 |
| EntrepriseOffresPage | C propriétaire | DELETE /offres/{id} | Sans corps | 204 suppression, 409 si candidatures |
| AdminOffresPage | A | GET /admin/offres | Aucun | 200 offres et visibilité |
| AdminOffresPage | A | PATCH /admin/offres/{id}/visibilite | Sans corps | 200 visible modifié |
| CandidatureForm | E | POST /offres/{offreId}/candidatures | multipart motivation, identité, diplome facultatif, cv facultatif si profil disponible | 201 EN_ATTENTE, sourceCv, 409 doublon ou identité |
| EtudiantCandidaturesPage | E | GET /etudiant/candidatures | statut facultatif | 200 dossiers propres, conventionAssociee, evaluation |
| EntrepriseCandidaturesPage | C | GET /entreprise/candidatures | offreId et statut facultatifs | 200 dossiers des offres propres et capacités |
| CandidatureCvButton | E titulaire, C propriétaire, A | GET /candidatures/{id}/cv | id candidature | 200 CV spécifique ou profil actuel, 403 ou 404 |
| EntrepriseCandidaturesPage | C propriétaire | PUT /candidatures/{id}/accepter | Sans corps | 200 ACCEPTEE, 409 si transition ou capacité impossible |
| EntrepriseCandidaturesPage | C propriétaire | PUT /candidatures/{id}/refuser | Sans corps | 200 REFUSEE |
| EvaluationModal | C propriétaire | POST /entreprise/candidatures/{id}/terminer | JSON note entière 0–20, commentaire facultatif ≤ 5 000 unités UTF-16 | 200 TERMINEE, evaluation, dateFinReelle, 409 si déjà terminé |
| AdminHome | A | GET /admin/utilisateurs | recherche facultative | 200 liste unifiée sans secret |
| AdminHome | A | GET /admin/etudiants | Aucun | 200 liste étudiante |
| AdminHome | A | GET /admin/entreprises | Aucun | 200 liste entreprise |
| AdminUserEditModal | A | PUT /admin/utilisateurs/{id} | email, motDePasse et confirmationMotDePasse si changement | 200 compte, révocation si changement, 409 conflit |
| AdminHome | A | PUT /admin/utilisateurs/{id}/bloquer | Sans corps | 200 actif false, sessions invalidées |
| AdminHome | A | PUT /admin/utilisateurs/{id}/debloquer | Sans corps | 200 actif true |
| AdminHome | A | DELETE /admin/utilisateurs/{id} | Sans corps | 204 après suppression autorisée |
| AdminConventionSection | A | GET /admin/convention-document | Aucun | 200 disponible, id, nomOriginal, taille, dateDepot |
| AdminConventionSection | A | POST /admin/convention-document | multipart fichier PDF ≤ 10 Mio | 200 nouvelle version courante |
| AdminConventionSection | A | GET /admin/convention-document/telecharger | Aucun | 200 PDF courant ou 404 |
| AdminCandidaturesPage | A | GET /admin/candidatures | statut de candidature facultatif | 200 dossiers complets. Échecs filtrés en React |
| AdminCandidaturesPage | A | PUT /admin/candidatures/{id}/confirmer | Sans corps | 200 EN_COURS avec demande EN_ATTENTE, 409 sans PDF valide |
| CandidatureDetails | E titulaire, C propriétaire | GET /candidatures/{id}/convention | id candidature | 200 PDF historique pour EN_COURS ou TERMINEE |
| ConventionEnvoiSuivi | A | POST /admin/conventions/{id}/relancer | Sans corps | 202 demande en file, 409 hors ECHEC ou dossier incompatible |

## Règles transversales

- `authApi.js`, `profilApi.js`, `offresApi.js`, `candidaturesApi.js`, `adminApi.js` et `conventionApi.js` utilisent le même client Axios. Aucun JWT ajouté aux appels publics de connexion et d’inscription.
- Corps offre obligatoire avec titre, description, duree en mois, secteur et dateLimite future. places, lieu, competences, dateDebut, dateFin selon le contrat R2. À la modification, lieu et competences vides retirent leur contenu. Les dates absentes conservent la valeur existante.
- L’identité complète requise au dépôt inclut nom, prenom, cne, cni, diplomes, province, ville, dateNaissance et lieuNaissance. Les diplômes sont des champs texte. Aucune route de téléversement de diplôme.
- `ACCEPTEE`, `EN_COURS` et `TERMINEE` consomment une place. Le statut de courriel reste indépendant. La consultation R10 s’arrête après 30 lectures périodiques, avec reprise manuelle. Le frontend ne choisit jamais de destinataire.
- Erreur JSON avec status, error, message et fieldErrors. 400 validation, 401 session absente, expirée, bloquée ou révoquée, 403 rôle ou propriété, 404 ressource absente, 409 conflit, 415 format non accepté, 500 incident interne. L’interface garde la saisie en cas d’échec métier. Les téléchargements traitent aussi les réponses d’erreur reçues sous forme de blob.
- La déconnexion efface les identifiants du navigateur. Un JWT déjà copié reste soumis à son expiration ou à l’invalidation du compte par version R8. Aucune route de révocation individuelle de déconnexion n’est prévue en R1–R10.
