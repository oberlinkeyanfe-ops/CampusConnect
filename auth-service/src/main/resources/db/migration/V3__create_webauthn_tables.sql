CREATE TABLE webauthn_credentials (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    credential_id VARCHAR(1024) NOT NULL,
    user_handle VARCHAR(128) NOT NULL,
    public_key_cose TEXT NOT NULL,
    signature_count BIGINT NOT NULL DEFAULT 0,
    transports VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_webauthn_credential_id UNIQUE (credential_id)
);

CREATE INDEX idx_webauthn_credentials_user
    ON webauthn_credentials(user_id);

CREATE INDEX idx_webauthn_credentials_user_handle
    ON webauthn_credentials(user_handle);

CREATE TABLE webauthn_challenges (
    id UUID PRIMARY KEY,
    purpose VARCHAR(20) NOT NULL,
    email VARCHAR(254) NOT NULL,
    options_json TEXT NOT NULL,
    first_name VARCHAR(80),
    last_name VARCHAR(80),
    password_hash VARCHAR(100),
    user_handle VARCHAR(128),
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_webauthn_challenge_purpose
        CHECK (purpose IN ('REGISTRATION', 'LOGIN'))
);

CREATE INDEX idx_webauthn_challenges_expiration
    ON webauthn_challenges(expires_at);

CREATE INDEX idx_webauthn_challenges_email
    ON webauthn_challenges(email);
