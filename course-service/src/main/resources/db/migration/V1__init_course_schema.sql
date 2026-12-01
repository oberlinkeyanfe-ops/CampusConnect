-- Service Cours : catalogue, liste des inscrits (alimentee par les evenements de l'Enrollment Service) et notes

CREATE TABLE courses (
    id            UUID         PRIMARY KEY,
    code          VARCHAR(20)  NOT NULL UNIQUE,
    title         VARCHAR(150) NOT NULL,
    description   VARCHAR(1000),
    credits       INTEGER      NOT NULL CHECK (credits BETWEEN 1 AND 30),
    semester      VARCHAR(5)   NOT NULL,
    level         VARCHAR(5)   NOT NULL,
    program       VARCHAR(100),
    capacity      INTEGER      NOT NULL CHECK (capacity BETWEEN 1 AND 5000),
    lecturer_id   UUID,
    lecturer_name VARCHAR(150),
    status        VARCHAR(20)  NOT NULL,
    version       BIGINT       NOT NULL DEFAULT 0,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at    TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_courses_lecturer ON courses (lecturer_id);
CREATE INDEX idx_courses_level ON courses (level, semester);

-- Copie locale des inscriptions (cohérence a terme via RabbitMQ) : sert a n'autoriser la notation
-- que pour les etudiants reellement inscrits, sans appel synchrone a l'Enrollment Service.
CREATE TABLE course_roster (
    id             UUID         PRIMARY KEY,
    course_id      UUID         NOT NULL REFERENCES courses (id) ON DELETE CASCADE,
    student_id     UUID         NOT NULL,
    enrollment_id  UUID         NOT NULL,
    matricule      VARCHAR(20),
    student_name   VARCHAR(150),
    active         BOOLEAN      NOT NULL,
    enrolled_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_roster_course_student UNIQUE (course_id, student_id)
);

CREATE INDEX idx_roster_student ON course_roster (student_id);

CREATE TABLE grades (
    id                    UUID         PRIMARY KEY,
    course_id             UUID         NOT NULL REFERENCES courses (id) ON DELETE CASCADE,
    student_id            UUID         NOT NULL,
    continuous_assessment NUMERIC(4,2) NOT NULL CHECK (continuous_assessment BETWEEN 0 AND 20),
    practical_work        NUMERIC(4,2) NOT NULL CHECK (practical_work BETWEEN 0 AND 20),
    exam                  NUMERIC(4,2) NOT NULL CHECK (exam BETWEEN 0 AND 20),
    comment               VARCHAR(500),
    recorded_by           UUID         NOT NULL,
    recorded_at           TIMESTAMP WITH TIME ZONE NOT NULL,
    version               BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uk_grade_course_student UNIQUE (course_id, student_id)
);

CREATE INDEX idx_grades_student ON grades (student_id);
