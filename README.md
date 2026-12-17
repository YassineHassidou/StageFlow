# StageFlow

## R10 — Envoi des conventions

Le backend démarre en mode `LOG` par défaut. La confirmation administrative enregistre une demande de simulation. Seule une acceptation SMTP réelle produit `ENVOYE`.

La [configuration R10 et le contrat API](docs/API-REPRISE.md#r10--configuration-et-exploitation-des-envois) détaillent les variables d’environnement, le serveur de capture local, la reprise et les relances. Sous PowerShell, `.\mvnw.cmd test "-Dtest=*R10*Test"` exécute les tests dédiés avec des PDF temporaires et H2 en mémoire.

## Configuration

The backend reads these optional environment variables. If they are omitted, the values below are used for local development:

| Variable | Development default | Purpose |
| --- | --- | --- |
| `STAGEFLOW_JWT_SECRET` | Required | Base64 secret used to sign JWTs (at least 32 decoded bytes). The application refuses to start when it is absent or invalid. |
| `STAGEFLOW_ADMIN_EMAIL` | Required | Email for the seeded administrator. |
| `STAGEFLOW_ADMIN_PASSWORD` | Required | Password for the seeded administrator. |
| `STAGEFLOW_ADMIN_NOM` | Required | Name for the seeded administrator. |

Set all four variables explicitly before starting the backend, including for local development. Generate a JWT key with at least 32 random bytes and Base64-encode it. For example, run `python -c "import base64,secrets; print(base64.b64encode(secrets.token_bytes(32)).decode())"`, then set the returned value as `STAGEFLOW_JWT_SECRET`. The application rejects missing credentials, invalid Base64, or undersized keys. Store deployment secrets in your secret manager. Maven tests use separate test-only values configured by Surefire.
