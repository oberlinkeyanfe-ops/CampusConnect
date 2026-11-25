CREATE SEQUENCE student_matricule_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE students (
    id             UUID PRIMARY KEY,
    user_id        UUID UNIQUE,
    matricule      VARCHAR(20)  NOT NULL UNIQUE,
    first_name     VARCHAR(80)  NOT NULL,
    last_name      VARCHAR(80)  NOT NULL,
    email          VARCHAR(150) NOT NULL UNIQUE,
    phone          VARCHAR(20),
    date_of_birth  DATE,
    gender         VARCHAR(1),
    program        VARCHAR(100),
    level          VARCHAR(3)   NOT NULL,
    status         VARCHAR(20)  NOT NULL,
    version        BIGINT       NOT NULL DEFAULT 0,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT chk_students_level  CHECK (level IN ('L1', 'L2', 'L3', 'M1', 'M2', 'D')),
    CONSTRAINT chk_students_status CHECK (status IN ('ACTIVE', 'SUSPENDED', 'GRADUATED', 'WITHDRAWN')),
    CONSTRAINT chk_students_gender CHECK (gender IS NULL OR gender IN ('M', 'F'))
);

CREATE INDEX idx_students_last_name ON students (lower(last_name));
CREATE INDEX idx_students_level ON students (level);
