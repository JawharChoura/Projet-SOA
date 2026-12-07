package com.billetterie.partner.soap;

import com.billetterie.partner.soap.generated.AlreadyCancelledFault;
import com.billetterie.partner.soap.generated.BookingNotFoundFault;
import com.billetterie.partner.soap.generated.InvalidDateFault;
import com.billetterie.partner.soap.generated.TripFullFault;
import com.billetterie.partner.soap.generated.TripNotFoundFault;
import java.util.Locale;
import org.springframework.oxm.XmlMappingException;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.stereotype.Component;
import org.springframework.ws.context.MessageContext;
import org.springframework.ws.server.endpoint.AbstractEndpointExceptionResolver;
import org.springframework.ws.soap.SoapFault;
import org.springframework.ws.soap.SoapMessage;

@Component
public class PartnerSoapFaultResolver extends AbstractEndpointExceptionResolver {

    private final Jaxb2Marshaller marshaller;

    public PartnerSoapFaultResolver(Jaxb2Marshaller partnerMarshaller) {
        this.marshaller = partnerMarshaller;
        setOrder(-1);
    }

    @Override
    protected boolean resolveExceptionInternal(MessageContext messageContext, Object endpoint, Exception exception) {
        Object detail = null;
        String reason;

        if (exception instanceof InvalidDateSoapException invalidDate) {
            reason = "Date de trajet invalide";
            InvalidDateFault fault = new InvalidDateFault();
            fault.setMessage(invalidDate.getMessage());
            fault.setDate(invalidDate.getDate());
            detail = fault;
        } else if (exception instanceof TripFullSoapException tripFull) {
            reason = "Places insuffisantes";
            TripFullFault fault = new TripFullFault();
            fault.setMessage(tripFull.getMessage());
            fault.setTrajetId(tripFull.getTripId());
            fault.setPlacesDisponibles(tripFull.getAvailablePlaces());
            detail = fault;
        } else if (exception instanceof TripNotFoundSoapException tripNotFound) {
            reason = "Trajet introuvable";
            TripNotFoundFault fault = new TripNotFoundFault();
            fault.setMessage(tripNotFound.getMessage());
            fault.setTrajetId(tripNotFound.getTripId());
            detail = fault;
        } else if (exception instanceof BookingNotFoundSoapException bookingNotFound) {
            reason = "Réservation partenaire introuvable";
            BookingNotFoundFault fault = new BookingNotFoundFault();
            fault.setMessage(bookingNotFound.getMessage());
            fault.setPartnerRef(bookingNotFound.getPartnerReference());
            detail = fault;
        } else if (exception instanceof AlreadyCancelledSoapException alreadyCancelled) {
            reason = "Réservation déjà annulée";
            AlreadyCancelledFault fault = new AlreadyCancelledFault();
            fault.setMessage(alreadyCancelled.getMessage());
            fault.setPartnerRef(alreadyCancelled.getPartnerReference());
            detail = fault;
        } else if (exception instanceof InvalidPartnerRequestException invalidRequest) {
            reason = invalidRequest.getMessage();
        } else {
            return false;
        }

        SoapMessage response = (SoapMessage) messageContext.getResponse();
        SoapFault soapFault = response.getSoapBody().addClientOrSenderFault(reason, Locale.FRENCH);
        if (detail != null) {
            try {
                marshaller.marshal(detail, soapFault.addFaultDetail().getResult());
            } catch (XmlMappingException marshalException) {
                throw new IllegalStateException("Impossible de sérialiser le détail SOAP", marshalException);
            }
        }
        return true;
    }
}
