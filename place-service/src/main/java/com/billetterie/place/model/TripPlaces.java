package com.billetterie.place.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "trip_places")
public class TripPlaces {

    @Id
    @Column(name = "trajet_id", nullable = false, length = 100)
    private String tripId;

    @Column(name = "capacite_totale", nullable = false)
    private int totalCapacity;

    @Column(name = "places_disponibles", nullable = false)
    private int availablePlaces;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected TripPlaces() {
    }

    public TripPlaces(String tripId, int capacity) {
        this.tripId = tripId;
        this.totalCapacity = capacity;
        this.availablePlaces = capacity;
    }

    public String getTripId() {
        return tripId;
    }

    public int getTotalCapacity() {
        return totalCapacity;
    }

    public int getAvailablePlaces() {
        return availablePlaces;
    }

    public long getVersion() {
        return version;
    }

    public void hold(int places) {
        if (places <= 0 || places > availablePlaces) {
            throw new IllegalArgumentException("Invalid number of places to hold");
        }
        availablePlaces -= places;
    }

    public void release(int places) {
        if (places <= 0 || availablePlaces + places > totalCapacity) {
            throw new IllegalStateException("Releasing places would exceed trip capacity");
        }
        availablePlaces += places;
    }
}
