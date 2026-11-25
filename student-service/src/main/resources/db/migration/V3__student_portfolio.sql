-- Profil enrichi par l'etudiant : presentation, competences et parcours (projets, stages...)
ALTER TABLE students ADD COLUMN headline VARCHAR(120);
ALTER TABLE students ADD COLUMN bio VARCHAR(1000);

CREATE TABLE student_skills (
    student_id  UUID        NOT NULL REFERENCES students (id) ON DELETE CASCADE,
    position    INTEGER     NOT NULL,
    skill       VARCHAR(40) NOT NULL,
    PRIMARY KEY (student_id, position)
);

CREATE TABLE student_experiences (
    id           UUID PRIMARY KEY,
    student_id   UUID         NOT NULL REFERENCES students (id) ON DELETE CASCADE,
    type         VARCHAR(20)  NOT NULL,
    title        VARCHAR(120) NOT NULL,
    organization VARCHAR(120),
    start_date   DATE         NOT NULL,
    end_date     DATE,
    description  VARCHAR(600),
    link         VARCHAR(200),
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT chk_experience_type CHECK (type IN ('PROJECT', 'INTERNSHIP', 'JOB', 'ASSOCIATION', 'CERTIFICATION', 'COMPETITION')),
    CONSTRAINT chk_experience_dates CHECK (end_date IS NULL OR end_date >= start_date)
);

CREATE INDEX idx_student_experiences_student ON student_experiences (student_id, start_date DESC);
