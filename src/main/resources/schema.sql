-- Migrate legacy H2 ENUM values to a nullable-compatible string column before Hibernate starts.
-- Existing rows are preserved; the application enum supplies the supported values.
ALTER TABLE IF EXISTS candidatures ALTER COLUMN statut SET DATA TYPE VARCHAR(32);

-- R8 : les anciens JWT signés portant un id correspondent à la version zéro.
ALTER TABLE IF EXISTS utilisateurs ADD COLUMN IF NOT EXISTS version_jeton BIGINT DEFAULT 0 NOT NULL;

-- R9 : une ligne stable à verrouiller, même avant le premier dépôt.
CREATE TABLE IF NOT EXISTS convention_courante (
    id BIGINT PRIMARY KEY CHECK (id = 1),
    document_id BIGINT
);
INSERT INTO convention_courante (id)
SELECT 1 WHERE NOT EXISTS (SELECT 1 FROM convention_courante WHERE id = 1);
ALTER TABLE IF EXISTS candidatures ADD COLUMN IF NOT EXISTS convention_document_id BIGINT;

-- R10 : seules les nouvelles confirmations créent une demande d’envoi.
ALTER TABLE IF EXISTS candidatures ADD COLUMN IF NOT EXISTS statut_envoi_convention VARCHAR(16);
ALTER TABLE IF EXISTS candidatures ADD COLUMN IF NOT EXISTS date_envoi_convention TIMESTAMP;
ALTER TABLE IF EXISTS candidatures ADD COLUMN IF NOT EXISTS date_derniere_tentative_convention TIMESTAMP;
ALTER TABLE IF EXISTS candidatures ADD COLUMN IF NOT EXISTS nombre_tentatives_convention INTEGER DEFAULT 0 NOT NULL;
ALTER TABLE IF EXISTS candidatures ADD COLUMN IF NOT EXISTS erreur_envoi_convention VARCHAR(255);
ALTER TABLE IF EXISTS candidatures ADD COLUMN IF NOT EXISTS envoi_simule BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE IF EXISTS candidatures ADD COLUMN IF NOT EXISTS resultat_incertain BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE IF EXISTS candidatures ADD COLUMN IF NOT EXISTS envoi_reserve BOOLEAN DEFAULT FALSE NOT NULL;
