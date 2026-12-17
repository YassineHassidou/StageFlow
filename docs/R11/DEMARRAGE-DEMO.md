# Démarrage et démonstration StageFlow

## Prérequis

- Java 17
- Node.js et npm (Node 22 utilisé pour la validation)
- Python 3 pour le scénario isolé
- Chrome pour les scénarios Playwright
- Dépendances frontend installées avec `npm install`

## Démarrage manuel avec stockage de démonstration

Dans PowerShell, fenêtre 1:

```powershell
cd C:\Users\LENOVO\Desktop\StageFlow
$env:STAGEFLOW_JWT_SECRET = python -c "import base64,secrets; print(base64.b64encode(secrets.token_bytes(48)).decode())"
$env:STAGEFLOW_ADMIN_EMAIL = 'admin-demo@example.test'
$env:STAGEFLOW_ADMIN_PASSWORD = 'Demo-Admin-2026!'
$env:STAGEFLOW_ADMIN_NOM = 'Administrateur Demo'
$env:SPRING_DATASOURCE_URL = 'jdbc:h2:file:./data/stageflow-demo;MODE=MySQL'
$env:STAGEFLOW_UPLOAD_DIR = './uploads-demo'
.\mvnw.cmd spring-boot:run
```

Les options Maven utilisent une base et un répertoire de documents dédiés à la démo. Le backend écoute sur `http://localhost:8080`. Le compte administrateur fictif est `admin-demo@example.test` avec le mot de passe défini dans la première fenêtre.

Dans une deuxième fenêtre PowerShell:

```powershell
cd 'C:\Users\LENOVO\Desktop\StageFlow FE'
npm install
npm run dev
```

Ouvrir `http://localhost:5173`. Le client utilise `http://localhost:8080` par défaut. Créer les comptes étudiant et entreprise via l'inscription. Le mode R10 par défaut est `LOG`: aucun courriel n'est transmis. Ne configurer un vrai SMTP qu'avec une boîte de test et un destinataire contrôlé.

## Scénarios Chrome isolés

Depuis le backend, lancer le serveur temporaire:

```powershell
python scripts\demo_r11.py
```

Il affiche un dossier `stageflow-demo-*` dans `%TEMP%`, construit le frontend vers ce dossier, démarre une base H2 isolée et ne transmet aucun courriel à l'extérieur. Garder la fenêtre ouverte. Dans une deuxième fenêtre backend, exécuter dans cet ordre:

```powershell
node scripts\e2e_r11.mjs principal C:\Users\LENOVO\AppData\Local\Temp\stageflow-demo-<dossier>
node scripts\e2e_r11.mjs relance C:\Users\LENOVO\AppData\Local\Temp\stageflow-demo-<dossier>
node scripts\e2e_r11.mjs reprise C:\Users\LENOVO\AppData\Local\Temp\stageflow-demo-<dossier>
node scripts\e2e_r11.mjs gestion C:\Users\LENOVO\AppData\Local\Temp\stageflow-demo-<dossier>
```

Remplacer `<dossier>` par le nom affiché. Avant `reprise`, créer le fichier `restart` dans le dossier temporaire, puis attendre le message `StageFlow disponible`:

```powershell
$demo = 'C:\Users\LENOVO\AppData\Local\Temp\stageflow-demo-<dossier>'
[IO.File]::WriteAllText((Join-Path $demo 'restart'), '1')
```

À la fin, arrêter proprement les serveurs:

```powershell
[IO.File]::WriteAllText((Join-Path $demo 'stop'), '1')
```

Les identifiants, données, fichiers, captures et messages SMTP restent dans le dossier temporaire.

## Tests locaux

```powershell
# Dans StageFlow
.\mvnw.cmd test

# Dans StageFlow FE
npm test
npm run build
```

Surefire fournit une clé JWT réservée aux tests. Pour démarrer le serveur hors Maven, définir une nouvelle valeur aléatoire de `STAGEFLOW_JWT_SECRET` pour chaque environnement.
