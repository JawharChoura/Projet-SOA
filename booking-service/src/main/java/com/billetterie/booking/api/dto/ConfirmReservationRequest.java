package com.billetterie.booking.api.dto;

import jakarta.validation.constraints.Size;

public class ConfirmReservationRequest {

    @Size(max = 40)
    private String paymentMethod;

    @Size(max = 128)
    private String paymentReference;

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public void setPaymentReference(String paymentReference) {
        this.paymentReference = paymentReference;
    }
}
