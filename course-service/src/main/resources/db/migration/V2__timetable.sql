-- Emploi du temps : salles et seances hebdomadaires.
-- Une seance rattache un cours a une salle sur un creneau ; l'enseignant et le semestre se lisent
-- sur le cours, pour qu'une reaffectation ou un changement de semestre s'applique sans recopie.

CREATE TABLE rooms (
    id         UUID PRIMARY KEY,
    code       VARCHAR(20)  NOT NULL UNIQUE,
    name       VARCHAR(120) NOT NULL,
    building   VARCHAR(120),
    capacity   INTEGER      NOT NULL CHECK (capacity > 0),
    type       VARCHAR(12)  NOT NULL CHECK (type IN ('AMPHI', 'CLASSROOM', 'LAB')),
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ  NOT NULL
);

CREATE TABLE class_sessions (
    id           UUID PRIMARY KEY,
    course_id    UUID        NOT NULL REFERENCES courses (id) ON DELETE CASCADE,
    room_id      UUID        NOT NULL REFERENCES rooms (id),
    day_of_week  VARCHAR(9)  NOT NULL
        CHECK (day_of_week IN ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY')),
    start_time   TIME        NOT NULL,
    end_time     TIME        NOT NULL,
    session_type VARCHAR(2)  NOT NULL CHECK (session_type IN ('CM', 'TD', 'TP')),
    created_at   TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_session_period CHECK (end_time > start_time)
);

-- Les recherches de conflit filtrent toujours par jour, puis par salle ou par cours.
CREATE INDEX idx_sessions_room_day ON class_sessions (room_id, day_of_week);
CREATE INDEX idx_sessions_course ON class_sessions (course_id);
