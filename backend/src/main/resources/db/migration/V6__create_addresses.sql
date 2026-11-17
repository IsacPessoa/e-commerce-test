CREATE TABLE addresses (
    id           BIGSERIAL PRIMARY KEY,
    user_id      BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    label        VARCHAR(50),
    recipient    VARCHAR(255) NOT NULL,
    cep          VARCHAR(8) NOT NULL CHECK (cep ~ '^[0-9]{8}$'),
    street       VARCHAR(255) NOT NULL,
    number       VARCHAR(20) NOT NULL,
    complement   VARCHAR(100),
    neighborhood VARCHAR(100) NOT NULL,
    city         VARCHAR(100) NOT NULL,
    state        VARCHAR(2) NOT NULL CHECK (state ~ '^[A-Z]{2}$'),
    created_at   TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_addresses_user_id ON addresses(user_id);
