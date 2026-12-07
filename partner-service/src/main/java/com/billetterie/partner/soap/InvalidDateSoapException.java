package com.billetterie.partner.soap;

public class InvalidDateSoapException extends RuntimeException {

    private final String date;

    public InvalidDateSoapException(String message, String date) {
        super(message);
        this.date = date;
    }

    public String getDate() {
        return date;
    }
}
