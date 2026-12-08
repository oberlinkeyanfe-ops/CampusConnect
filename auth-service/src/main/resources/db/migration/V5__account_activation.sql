-- Comptes ouverts par l'administration : pas de mot de passe tant que le titulaire ne l'a pas défini.
ALTER TABLE users ALTER COLUMN password_hash DROP NOT NULL;
ALTER TABLE users ADD COLUMN matricule VARCHAR(20);
ALTER TABLE users ADD COLUMN activation_hash VARCHAR(64);
ALTER TABLE users ADD COLUMN activation_attempts INTEGER NOT NULL DEFAULT 0;
ALTER TABLE users ADD CONSTRAINT uk_users_matricule UNIQUE (matricule);
