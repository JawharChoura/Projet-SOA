package com.billetterie.partner.soap;

public class AlreadyCancelledSoapException extends RuntimeException {

    private final String partnerReference;

    public AlreadyCancelledSoapException(String partnerReference) {
        super("Réservation déjà annulée: " + partnerReference);
        this.partnerReference = partnerReference;
    }

    public String getPartnerReference() {
        return partnerReference;
    }
}
