package com.billetterie.partner.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class PartnerModeValidator {

    private final String mode;

    public PartnerModeValidator(@Value("${partner.mode:SIMULATED}") String mode) {
        this.mode = mode;
    }

    @PostConstruct
    void validateMode() {
        if (!"SIMULATED".equalsIgnoreCase(mode)) {
            throw new IllegalStateException(
                    "PARTNER_MODE=" + mode
                            + " n'est pas pris en charge : le connecteur externe exige le WSDL du fournisseur.");
        }
    }
}
