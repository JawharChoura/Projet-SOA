package com.billetterie.partner.soap;

public class TripFullSoapException extends RuntimeException {

    private final String tripId;
    private final int availablePlaces;

    public TripFullSoapException(String tripId, int availablePlaces) {
        super("Trajet " + tripId + " : " + availablePlaces + " place(s) disponible(s)");
        this.tripId = tripId;
        this.availablePlaces = availablePlaces;
    }

    public String getTripId() {
        return tripId;
    }

    public int getAvailablePlaces() {
        return availablePlaces;
    }
}
