CREATE TABLE partner_trips (
    trip_id VARCHAR(128) PRIMARY KEY,
    partner_code VARCHAR(128) NOT NULL,
    origin VARCHAR(120) NOT NULL,
    destination VARCHAR(120) NOT NULL,
    departure_at TIMESTAMP WITH TIME ZONE NOT NULL,
    arrival_at TIMESTAMP WITH TIME ZONE NOT NULL,
    price NUMERIC(12, 2) NOT NULL CHECK (price >= 0),
    capacity INTEGER NOT NULL CHECK (capacity > 0),
    available_places INTEGER NOT NULL CHECK (available_places >= 0 AND available_places <= capacity),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_partner_trips_search
    ON partner_trips (lower(origin), lower(destination), departure_at);

CREATE TABLE partner_bookings (
    booking_id UUID PRIMARY KEY,
    partner_ref VARCHAR(64) NOT NULL,
    reservation_id VARCHAR(64) NOT NULL,
    trip_id VARCHAR(128) NOT NULL REFERENCES partner_trips (trip_id),
    number_of_places INTEGER NOT NULL CHECK (number_of_places > 0),
    traveler_last_name VARCHAR(100) NOT NULL,
    traveler_first_name VARCHAR(100) NOT NULL,
    traveler_email VARCHAR(320) NOT NULL,
    traveler_phone VARCHAR(16),
    status VARCHAR(20) NOT NULL CHECK (status IN ('CONFIRMEE', 'ANNULEE')),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_partner_bookings_reference UNIQUE (partner_ref),
    CONSTRAINT uk_partner_bookings_reservation UNIQUE (reservation_id)
);
