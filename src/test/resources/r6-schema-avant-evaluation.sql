-- Complète le schéma historique du test R3 avec les données synthétiques R6.
ALTER TABLE candidatures ALTER COLUMN statut SET DATA TYPE VARCHAR(32);
ALTER TABLE candidatures ADD COLUMN source_cv VARCHAR(32);
ALTER TABLE candidatures ADD COLUMN motivation VARCHAR(3000);
ALTER TABLE candidatures ADD COLUMN date_confirmation TIMESTAMP;
ALTER TABLE etudiants ADD COLUMN cv_profil_fichier VARCHAR(255);
ALTER TABLE etudiants ADD COLUMN cv_profil_nom_original VARCHAR(255);

UPDATE etudiants SET cv_profil_fichier = 'r6-profil.pdf', cv_profil_nom_original = 'profil.pdf' WHERE id = -1;
UPDATE candidatures SET source_cv = 'PROFIL', motivation = 'Motivation historique R6.' WHERE id = -1;

INSERT INTO offres (id, titre, description, duree, date_publication, entreprise_id) VALUES
    (-2, 'Offre acceptée', 'Offre synthétique R6', 2, DATE '2026-01-01', -2),
    (-3, 'Offre refusée', 'Offre synthétique R6', 2, DATE '2026-01-01', -2),
    (-4, 'Stage en cours', 'Offre synthétique R6', 2, DATE '2026-01-01', -2),
    (-5, 'Stage historique', 'Offre synthétique R6', 2, DATE '2026-01-01', -2);
INSERT INTO candidatures (id, date_candidature, statut, etudiant_id, offre_id, source_cv, cv_fichier,
                          cv_nom_original, date_confirmation) VALUES
    (-2, TIMESTAMP '2026-01-02 10:00:00', 'ACCEPTEE', -1, -2, 'CANDIDATURE', 'r6-stage.pdf', 'stage.pdf', NULL),
    (-3, TIMESTAMP '2026-01-02 10:00:00', 'REFUSEE', -1, -3, NULL, NULL, NULL, NULL),
    (-4, TIMESTAMP '2026-01-02 10:00:00', 'EN_COURS', -1, -4, 'PROFIL', NULL, NULL, TIMESTAMP '2026-01-03 10:00:00'),
    (-5, TIMESTAMP '2026-01-02 10:00:00', 'TERMINEE', -1, -5, NULL, NULL, NULL, NULL);
