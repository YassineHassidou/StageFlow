# Rapport de validation R11

## État initial

Le projet est composé de deux dépôts indépendants: backend Spring Boot (`StageFlow`) et frontend React/Vite (`StageFlow FE`). Le backend contient l'API REST, H2, JWT, les trois rôles, les CV, les conventions PDF, les évaluations et le suivi R10. Le frontend sépare API, contexte d'authentification, routes, composants, pages et styles.

Les deux dépôts contenaient déjà de nombreuses modifications locales non commitées et de nouveaux fichiers. Le backend avait aussi une base H2 persistante modifiée (`data/stageflow.mv.db`, `data/stageflow.trace.db`); elle n'a pas été réinitialisée. Les tests utilisent H2 en mémoire. Le frontend avait des modifications locales dans les sources, les dépendances et `dist`; elles ont été préservées.

## Correction

La clé JWT et les identifiants admin de repli étaient connus et publiés dans le README. Le backend exige désormais `STAGEFLOW_JWT_SECRET`, `STAGEFLOW_ADMIN_EMAIL`, `STAGEFLOW_ADMIN_PASSWORD` et `STAGEFLOW_ADMIN_NOM`; une clé invalide ou de moins de 256 bits empêche aussi le démarrage. Surefire et le serveur de démonstration isolé reçoivent des valeurs fictives explicites. Le README demande une clé aléatoire et des identifiants configurés.

## Validation exécutée

| Vérification | Résultat | Preuve |
|---|---|---|
| Backend Maven, après configuration JWT et admin obligatoire | 256 tests, 256 réussis, 0 échec, 0 erreur, 0 ignoré | `mvnw.cmd test`, `target/surefire-reports` |
| Contexte Spring après configuration finale du répertoire d'uploads | 1 test réussi | `mvnw.cmd -Dtest=StageFlowApplicationTests test` |
| Tests frontend | 19 réussis, 0 échec | `npm test` dans `StageFlow FE` |
| Build frontend | Réussi, 150 modules transformés | `npm run build` |
| Parcours navigateur principal | Réussi: trois rôles, offre, CV, candidature, confirmation, SMTP, PDF, évaluation et autorisations | `scripts/e2e_r11.mjs principal` |
| Relance après échec SMTP | Réussi: ECHEC, relance manuelle, capture SMTP locale et historique conservé | `scripts/e2e_r11.mjs relance` |
| Persistance après redémarrage | Réussi: deux dossiers, PDF historiques et état d'envoi conservés; aucun renvoi automatique | `scripts/e2e_r11.mjs reprise` |
| Gestion administrative | Réussi: blocage/déblocage, édition/suppression, refus, clôture, annulation clavier, accès document tiers interdit | `scripts/e2e_r11.mjs gestion` |
| Responsive | Largeurs 390, 768, 1280 et 1920 px vérifiées dans Chrome headless | Journaux et captures navigateur |
| Console et requêtes | Aucun problème JS, HTTP inattendu ou débordement dans les scénarios réussis | Rapports JSON du dossier E2E temporaire |
| `git diff --check` backend | Réussi | commande Git |

Les scénarios Chrome n'utilisent que des comptes fictifs, une base H2 temporaire et un SMTP local de capture. Après avoir rendu les identifiants admin obligatoires, le lanceur et le parcours principal ont été rejoués; le démarrage et le parcours ont réussi. Un essai de reprise pendant le redémarrage a rencontré un refus de connexion transitoire; relancé après le retour du serveur, il a réussi. Le serveur temporaire a ensuite été arrêté.

## Matrice des phases

| Phase | Fonctionnalités | Résultat | Preuve |
|---|---|---|---|
| R1–R2 | Inscription, connexion, JWT, rôles et routes protégées | Validée | Tests R3/R11, navigateur |
| R3 | Profil, conflits d'identité, candidature et motivation | Validée | `StageFlowR3IntegrationTest`, `EtudiantCvProfilIntegrationTest`, navigateur |
| R4–R5 | CV profil/spécifique, remplacement, téléchargement, autorisations | Validée | Tests CV, scénarios principal/relance |
| R6 | Transitions, décisions, clôture et capacité | Validée | `StageFlowR6IntegrationTest`, navigateur |
| R7 | Terminaison, note/commentaire et consultation | Validée | `StageFlowR7IntegrationTest`, navigateur |
| R8 | Gestion des comptes et offres, invalidation et droits | Validée | `StageFlowR8IntegrationTest`, scénario gestion |
| R9 | PDF, historique, téléchargements autorisés | Validée | `StageFlowR9IntegrationTest`, navigateur principal/relance/reprise |
| R10 | LOG/SMTP, échec, relance manuelle, suivi et reprise | Validée | Tests R10, scénarios principal/relance/reprise |

La correspondance détaillée UI/API est dans [MATRICE-API.md](MATRICE-API.md), et les contrats détaillés dans [API-REPRISE.md](../API-REPRISE.md).

## Limites non vérifiées

- Aucun script lint n'existe dans `package.json`.
- Chrome headless est le seul navigateur vérifié; autres navigateurs et appareils physiques non vérifiés.
- SMTP de production non testé. Le mode LOG simule et ne transmet rien; l'E2E utilise un SMTP de capture local.
- La persistance est testée sous H2 fichier isolé, pas avec un serveur MySQL externe.
- Les tests et la revue ne prouvent pas l'absence absolue de défauts.

## Démonstration

Voir [DEMARRAGE-DEMO.md](DEMARRAGE-DEMO.md) pour les commandes et scénarios rejouables.

## Conclusion

**R11 PARTIELLEMENT VALIDÉE.** Les suites disponibles, le build et les parcours Chrome ont réussi, et la clé JWT connue a été supprimée. Lint, SMTP de production, autres navigateurs et MySQL restent non vérifiés.
