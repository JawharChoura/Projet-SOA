package com.billetterie.partner.soap;

public class BookingNotFoundSoapException extends RuntimeException {

    private final String partnerReference;

    public BookingNotFoundSoapException(String partnerReference) {
        super("Réservation introuvable: " + partnerReference);
        this.partnerReference = partnerReference;
    }

    public String getPartnerReference() {
        return partnerReference;
    }
}
