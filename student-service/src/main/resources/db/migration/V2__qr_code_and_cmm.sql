-- Jeton public non devinable porte par le QR code de la carte etudiant
ALTER TABLE students ADD COLUMN public_token UUID;
UPDATE students SET public_token = gen_random_uuid() WHERE public_token IS NULL;
ALTER TABLE students ALTER COLUMN public_token SET NOT NULL;
ALTER TABLE students ADD CONSTRAINT uq_students_public_token UNIQUE (public_token);

-- Cours de Genie Logiciel evalues dans le modele de maturite (CMM)
CREATE TABLE cmm_courses (
    code        VARCHAR(20)  PRIMARY KEY,
    title       VARCHAR(150) NOT NULL,
    description VARCHAR(500)
);

-- Evaluation d'un domaine cle (KPA) d'un etudiant pour un cours
CREATE TABLE cmm_assessments (
    id           UUID PRIMARY KEY,
    student_id   UUID        NOT NULL REFERENCES students (id) ON DELETE CASCADE,
    course_code  VARCHAR(20) NOT NULL REFERENCES cmm_courses (code),
    kpa          VARCHAR(40) NOT NULL,
    score        INTEGER     NOT NULL,
    comment      VARCHAR(500),
    assessed_by  UUID,
    assessed_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_cmm_assessment UNIQUE (student_id, course_code, kpa),
    CONSTRAINT chk_cmm_score CHECK (score BETWEEN 0 AND 100)
);

CREATE INDEX idx_cmm_assessments_student ON cmm_assessments (student_id);

INSERT INTO cmm_courses (code, title, description) VALUES
 ('INF4057', 'Architecture logicielle et microservices', 'Conception, conteneurisation, orchestration, supervision et CI/CD'),
 ('GL-REQ',  'Ingénierie des exigences', 'Recueil, spécification et validation des besoins'),
 ('GL-MOD',  'Modélisation et conception orientée objet', 'UML, patrons de conception, DDD'),
 ('GL-TEST', 'Tests et qualité logicielle', 'Tests unitaires, integration, contrat, bout en bout, charge'),
 ('GL-PROJ', 'Gestion de projet logiciel', 'Planification, méthodes agiles, suivi et estimation'),
 ('GL-DEVOPS', 'DevOps et intégration continue', 'Pipelines CI/CD, déploiement, observabilité');
