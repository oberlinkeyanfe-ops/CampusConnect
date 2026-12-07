-- Photo d'identite de l'etudiant.
-- L'image est normalisee par le service (JPEG 413 x 531 px, soit 35 x 45 mm a 300 ppp) avant stockage :
-- la table ne contient donc jamais le fichier d'origine ni ses metadonnees (EXIF, position GPS).
CREATE TABLE student_photos (
    student_id   UUID PRIMARY KEY REFERENCES students (id) ON DELETE CASCADE,
    content      BYTEA       NOT NULL,
    content_type VARCHAR(40) NOT NULL,
    width        INTEGER     NOT NULL CHECK (width > 0),
    height       INTEGER     NOT NULL CHECK (height > 0),
    updated_at   TIMESTAMPTZ NOT NULL
);

-- Horodatage recopie sur le dossier : la liste des etudiants sait ainsi qui a une photo,
-- et l'interface l'utilise comme version pour invalider son cache, sans charger l'image.
ALTER TABLE students ADD COLUMN photo_updated_at TIMESTAMPTZ;
