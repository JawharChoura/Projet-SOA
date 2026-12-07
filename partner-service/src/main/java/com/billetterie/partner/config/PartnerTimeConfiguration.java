package com.billetterie.partner.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PartnerTimeConfiguration {

    @Bean
    Clock partnerClock() {
        return Clock.systemUTC();
    }
}
