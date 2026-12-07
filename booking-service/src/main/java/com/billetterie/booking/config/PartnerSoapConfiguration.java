package com.billetterie.booking.config;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.transport.WebServiceMessageSender;
import org.springframework.ws.transport.http.HttpUrlConnectionMessageSender;

@Configuration
public class PartnerSoapConfiguration {

    @Bean
    public Jaxb2Marshaller partnerMarshaller() {
        Jaxb2Marshaller marshaller = new Jaxb2Marshaller();
        marshaller.setContextPath("com.billetterie.partner.soap.generated");
        return marshaller;
    }

    @Bean
    public WebServiceMessageSender partnerMessageSender(
            @Value("${soap.partner.connection-timeout-ms:3000}") int connectionTimeoutMillis,
            @Value("${soap.partner.read-timeout-ms:5000}") int readTimeoutMillis) {
        HttpUrlConnectionMessageSender sender = new HttpUrlConnectionMessageSender();
        sender.setConnectionTimeout(Duration.ofMillis(connectionTimeoutMillis));
        sender.setReadTimeout(Duration.ofMillis(readTimeoutMillis));
        return sender;
    }

    @Bean
    public WebServiceTemplate partnerWebServiceTemplate(
            Jaxb2Marshaller partnerMarshaller,
            WebServiceMessageSender partnerMessageSender) {
        WebServiceTemplate template = new WebServiceTemplate(partnerMarshaller);
        template.setMessageSender(partnerMessageSender);
        return template;
    }
}
