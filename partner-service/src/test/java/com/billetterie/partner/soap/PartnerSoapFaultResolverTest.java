package com.billetterie.partner.soap;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.ws.context.DefaultMessageContext;
import org.springframework.ws.context.MessageContext;
import org.springframework.ws.soap.SoapMessage;
import org.springframework.ws.soap.saaj.SaajSoapMessageFactory;
import org.springframework.ws.soap.SoapVersion;

class PartnerSoapFaultResolverTest {

    private PartnerSoapFaultResolver resolver;
    private SaajSoapMessageFactory messageFactory;

    @BeforeEach
    void setUp() throws Exception {
        Jaxb2Marshaller marshaller = new Jaxb2Marshaller();
        marshaller.setContextPath("com.billetterie.partner.soap.generated");
        marshaller.afterPropertiesSet();
        resolver = new PartnerSoapFaultResolver(marshaller);

        messageFactory = new SaajSoapMessageFactory();
        messageFactory.setSoapVersion(SoapVersion.SOAP_11);
        messageFactory.afterPropertiesSet();
    }

    @Test
    void invalidDateFaultIncludesItsContractDetail() throws Exception {
        assertFault(
                new InvalidDateSoapException("La date est passée", "2026-11-20"),
                "InvalidDateFault",
                "2026-11-20");
    }

    @Test
    void tripFullFaultIncludesItsContractDetail() throws Exception {
        assertFault(
                new TripFullSoapException("TUN-SFX-001", 0),
                "TripFullFault",
                "TUN-SFX-001");
    }

    @Test
    void tripNotFoundFaultIncludesItsContractDetail() throws Exception {
        assertFault(
                new TripNotFoundSoapException("TUN-SFX-001"),
                "TripNotFoundFault",
                "TUN-SFX-001");
    }

    @Test
    void bookingNotFoundFaultIncludesItsContractDetail() throws Exception {
        assertFault(
                new BookingNotFoundSoapException("PART-001"),
                "BookingNotFoundFault",
                "PART-001");
    }

    @Test
    void alreadyCancelledFaultIncludesItsContractDetail() throws Exception {
        assertFault(
                new AlreadyCancelledSoapException("PART-001"),
                "AlreadyCancelledFault",
                "PART-001");
    }

    private void assertFault(Exception exception, String faultElement, String expectedValue) throws Exception {
        MessageContext messageContext = new DefaultMessageContext(
                messageFactory.createWebServiceMessage(),
                messageFactory);

        assertThat(resolver.resolveException(messageContext, null, exception)).isTrue();

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ((SoapMessage) messageContext.getResponse()).writeTo(output);
        String soapXml = output.toString(StandardCharsets.UTF_8);
        assertThat(soapXml).contains(faultElement, expectedValue);
    }
}
