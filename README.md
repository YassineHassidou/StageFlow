# StageFlow

## Configuration

The backend reads these optional environment variables. If they are omitted, the values below are used for local development:

| Variable | Development default | Purpose |
| --- | --- | --- |
| `STAGEFLOW_JWT_SECRET` | `VNkHAhoHPfkPaIat9J6KqgGyNRjK3D0iFmIynNjzlPpa9j29` | Base64 secret used to sign JWTs (48 characters; decodes to 36 bytes). |
| `STAGEFLOW_ADMIN_EMAIL` | `admin@stageflow.local` | Email for the seeded administrator. |
| `STAGEFLOW_ADMIN_PASSWORD` | `StageFlow-Admin-Dev-2026` | Password for the seeded administrator. |
| `STAGEFLOW_ADMIN_NOM` | `Administrateur` | Name for the seeded administrator. |

Set all four variables explicitly for a real deployment. Generate a JWT secret with at least 32 random bytes and Base64-encode it. For example, run `python -c "import base64,secrets; print(base64.b64encode(secrets.token_bytes(32)).decode())"`. The result is a valid Base64 value; configure it as `STAGEFLOW_JWT_SECRET`. The application rejects invalid Base64 and values that decode to fewer than 32 bytes. Use unique admin credentials and store all deployment secrets in your deployment's secret manager. Never use the development defaults in production.