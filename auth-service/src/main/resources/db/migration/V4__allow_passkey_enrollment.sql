ALTER TABLE webauthn_challenges
    DROP CONSTRAINT IF EXISTS chk_webauthn_challenge_purpose;

ALTER TABLE webauthn_challenges
    ADD CONSTRAINT chk_webauthn_challenge_purpose
    CHECK (purpose IN ('REGISTRATION', 'LOGIN', 'ENROLLMENT'));
