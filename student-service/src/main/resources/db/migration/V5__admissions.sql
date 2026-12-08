-- Demandes d'admission : déposées sans compte, instruites par la scolarité.
CREATE TABLE admissions (
    id                    UUID PRIMARY KEY,
    code_hash             VARCHAR(64)  NOT NULL UNIQUE,
    first_name            VARCHAR(80)  NOT NULL,
    last_name             VARCHAR(80)  NOT NULL,
    personal_email        VARCHAR(150) NOT NULL,
    phone                 VARCHAR(20),
    date_of_birth         DATE         NOT NULL,
    gender                VARCHAR(1),
    previous_diploma      VARCHAR(120) NOT NULL,
    previous_institution  VARCHAR(150) NOT NULL,
    graduation_year       INTEGER      NOT NULL,
    average               NUMERIC(4,2) NOT NULL,
    program               VARCHAR(100) NOT NULL,
    level                 VARCHAR(3)   NOT NULL,
    status                VARCHAR(20)  NOT NULL,
    decision_reason       VARCHAR(500),
    decided_at            TIMESTAMP WITH TIME ZONE,
    decided_by            UUID,
    student_id            UUID REFERENCES students (id) ON DELETE SET NULL,
    matricule             VARCHAR(20),
    institutional_email   VARCHAR(150),
    version               BIGINT       NOT NULL DEFAULT 0,
    created_at            TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT chk_admissions_status  CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED')),
    CONSTRAINT chk_admissions_average CHECK (average >= 0 AND average <= 20),
    CONSTRAINT chk_admissions_gender  CHECK (gender IS NULL OR gender IN ('M', 'F'))
);

CREATE INDEX idx_admissions_status ON admissions (status, created_at);
-- Une seule demande en cours d'instruction par adresse de contact.
CREATE UNIQUE INDEX uk_admissions_pending_email ON admissions (lower(personal_email)) WHERE status = 'PENDING';
