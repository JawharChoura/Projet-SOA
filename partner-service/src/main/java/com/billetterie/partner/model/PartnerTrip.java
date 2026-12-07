package com.billetterie.partner.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Entity
@Table(name = "partner_trips")
public class PartnerTrip {

    @Id
    @Column(name = "trip_id", nullable = false, length = 128)
    private String id;

    @Column(name = "partner_code", nullable = false, length = 128)
    private String partnerCode;

    @Column(name = "origin", nullable = false, length = 120)
    private String origin;

    @Column(name = "destination", nullable = false, length = 120)
    private String destination;

    @Enumerated(EnumType.STRING)
    @Column(name = "vehicle_type", nullable = false, length = 24)
    private VehicleType vehicleType;

    @Column(name = "departure_at", nullable = false)
    private OffsetDateTime departureAt;

    @Column(name = "arrival_at", nullable = false)
    private OffsetDateTime arrivalAt;

    @Column(name = "price", nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(name = "capacity", nullable = false)
    private int capacity;

    @Column(name = "available_places", nullable = false)
    private int availablePlaces;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected PartnerTrip() {
    }

    public PartnerTrip(
            String id,
            String partnerCode,
            String origin,
            String destination,
            OffsetDateTime departureAt,
            OffsetDateTime arrivalAt,
            BigDecimal price,
            int capacity,
            VehicleType vehicleType) {
        this.id = id;
        this.partnerCode = partnerCode;
        this.origin = origin;
        this.destination = destination;
        this.departureAt = departureAt;
        this.arrivalAt = arrivalAt;
        this.price = price;
        this.capacity = capacity;
        this.vehicleType = vehicleType;
        this.availablePlaces = capacity;
    }

    public void reserve(int numberOfPlaces) {
        if (numberOfPlaces <= 0 || numberOfPlaces > availablePlaces) {
            throw new IllegalArgumentException("Le nombre de places à réserver est invalide");
        }
        availablePlaces -= numberOfPlaces;
    }

    public void release(int numberOfPlaces) {
        if (numberOfPlaces <= 0 || availablePlaces + numberOfPlaces > capacity) {
            throw new IllegalArgumentException("La libération dépasserait la capacité du trajet");
        }
        availablePlaces += numberOfPlaces;
    }

    public void updateDetails(
            String origin,
            String destination,
            OffsetDateTime departureAt,
            OffsetDateTime arrivalAt,
            BigDecimal price,
            VehicleType vehicleType) {
        this.origin = origin;
        this.destination = destination;
        this.departureAt = departureAt;
        this.arrivalAt = arrivalAt;
        this.price = price;
        this.vehicleType = vehicleType;
    }

    public void retire() {
        active = false;
    }

    public String getId() {
        return id;
    }

    public String getPartnerCode() {
        return partnerCode;
    }

    public String getOrigin() {
        return origin;
    }

    public String getDestination() {
        return destination;
    }

    public VehicleType getVehicleType() {
        return vehicleType;
    }

    public OffsetDateTime getDepartureAt() {
        return departureAt;
    }

    public OffsetDateTime getArrivalAt() {
        return arrivalAt;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public int getCapacity() {
        return capacity;
    }

    public int getAvailablePlaces() {
        return availablePlaces;
    }

    public boolean isActive() {
        return active;
    }
}
