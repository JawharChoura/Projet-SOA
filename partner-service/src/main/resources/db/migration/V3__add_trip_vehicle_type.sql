ALTER TABLE partner_trips
    ADD COLUMN vehicle_type VARCHAR(24) NOT NULL DEFAULT 'BUS'
    CHECK (vehicle_type IN ('BUS', 'TRAIN', 'PLANE', 'CAR'));
