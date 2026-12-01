-- Service Inscriptions

-- Places par cours : la capacite est recopiee depuis le Service Cours a chaque inscription,
-- le compteur est incremente par une seule requete conditionnelle (aucune survente possible,
-- meme avec plusieurs instances et des centaines d'inscriptions simultanees).
CREATE TABLE course_seats (
    course_id  UUID    PRIMARY KEY,
    capacity   INTEGER NOT NULL CHECK (capacity >= 0),
    enrolled   INTEGER NOT NULL DEFAULT 0 CHECK (enrolled >= 0),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE enrollments (
    id            UUID         PRIMARY KEY,
    student_id    UUID         NOT NULL,
    course_id     UUID         NOT NULL,
    course_code   VARCHAR(20)  NOT NULL,
    course_title  VARCHAR(150) NOT NULL,
    matricule     VARCHAR(20),
    student_name  VARCHAR(150),
    student_email VARCHAR(150),
    status        VARCHAR(20)  NOT NULL,
    enrolled_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    enrolled_by   UUID         NOT NULL,
    cancelled_at  TIMESTAMP WITH TIME ZONE,
    cancelled_by  UUID,
    version       BIGINT       NOT NULL DEFAULT 0,
    -- Une ligne par couple etudiant / cours : une reinscription reactive la ligne annulee
    CONSTRAINT uk_enrollment_student_course UNIQUE (student_id, course_id)
);

CREATE INDEX idx_enrollments_course ON enrollments (course_id, status);
CREATE INDEX idx_enrollments_student ON enrollments (student_id, status);

CREATE TABLE outbox_events (
    id           UUID PRIMARY KEY,
    aggregate_id UUID NOT NULL,
    event_type   VARCHAR(100) NOT NULL,
    payload      JSONB NOT NULL,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published_at TIMESTAMP WITH TIME ZONE,
    attempts     INTEGER NOT NULL DEFAULT 0,
    last_error   TEXT
);

CREATE INDEX idx_outbox_events_pending ON outbox_events (created_at) WHERE published_at IS NULL;
