CREATE TABLE trip_places (
    trajet_id VARCHAR(100) PRIMARY KEY,
    capacite_totale INTEGER NOT NULL CHECK (capacite_totale > 0),
    places_disponibles INTEGER NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_trip_places_available
        CHECK (places_disponibles >= 0 AND places_disponibles <= capacite_totale)
);

CREATE TABLE place_holds (
    hold_id UUID PRIMARY KEY,
    reservation_id VARCHAR(128) NOT NULL UNIQUE,
    trajet_id VARCHAR(100) NOT NULL REFERENCES trip_places (trajet_id),
    nb_places INTEGER NOT NULL CHECK (nb_places > 0),
    status VARCHAR(16) NOT NULL CHECK (status IN ('ACTIVE', 'CONFIRMED', 'RELEASED', 'EXPIRED')),
    expires_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_place_holds_expiration
    ON place_holds (expires_at)
    WHERE status = 'ACTIVE';
