CREATE TABLE partner_trips (
    trajet_id VARCHAR(128) PRIMARY KEY,
    code_partenaire VARCHAR(128) NOT NULL,
    origine VARCHAR(120) NOT NULL,
    destination VARCHAR(120) NOT NULL,
    depart_at TIMESTAMPTZ NOT NULL,
    arrivee_at TIMESTAMPTZ NOT NULL,
    prix NUMERIC(12, 2) NOT NULL CHECK (prix >= 0),
    places_partenaire INTEGER NOT NULL CHECK (places_partenaire >= 0),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE travelers (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL UNIQUE,
    nom VARCHAR(50),
    prenom VARCHAR(50),
    email VARCHAR(255) NOT NULL,
    telephone VARCHAR(32),
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE reservations (
    id UUID PRIMARY KEY,
    voyageur_id UUID NOT NULL REFERENCES travelers (id),
    trajet_id VARCHAR(128) NOT NULL REFERENCES partner_trips (trajet_id),
    nb_places INTEGER NOT NULL CHECK (nb_places BETWEEN 1 AND 6),
    statut VARCHAR(16) NOT NULL CHECK (statut IN ('EN_ATTENTE', 'CONFIRMEE', 'ANNULEE', 'EXPIREE')),
    montant NUMERIC(12, 2) NOT NULL CHECK (montant >= 0),
    hold_expires_at TIMESTAMPTZ NOT NULL,
    partner_ref VARCHAR(128),
    payment_method VARCHAR(40),
    payment_reference VARCHAR(128),
    inventory_released BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_reservations_traveler ON reservations (voyageur_id, created_at DESC);
CREATE INDEX idx_reservations_pending_expiration
    ON reservations (hold_expires_at)
    WHERE statut = 'EN_ATTENTE';

CREATE TABLE tickets (
    id UUID PRIMARY KEY,
    reservation_id UUID NOT NULL UNIQUE REFERENCES reservations (id),
    numero VARCHAR(40) NOT NULL UNIQUE,
    qr_code TEXT NOT NULL,
    issued_at TIMESTAMPTZ NOT NULL
);
