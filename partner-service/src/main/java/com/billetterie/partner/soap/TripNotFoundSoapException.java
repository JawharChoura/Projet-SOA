package com.billetterie.partner.soap;

public class TripNotFoundSoapException extends RuntimeException {

    private final String tripId;

    public TripNotFoundSoapException(String tripId) {
        super("Trajet introuvable: " + tripId);
        this.tripId = tripId;
    }

    public String getTripId() {
        return tripId;
    }
}
