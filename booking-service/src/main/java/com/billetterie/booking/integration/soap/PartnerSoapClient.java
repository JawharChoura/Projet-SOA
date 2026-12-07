package com.billetterie.booking.integration.soap;

import com.billetterie.booking.api.DownstreamServiceException;
import com.billetterie.booking.api.BookingException;
import com.billetterie.booking.model.TravelerProfile;
import com.billetterie.partner.soap.generated.CancelBookingRequest;
import com.billetterie.partner.soap.generated.CancelBookingResponse;
import com.billetterie.partner.soap.generated.ConfirmBookingRequest;
import com.billetterie.partner.soap.generated.ConfirmBookingResponse;
import com.billetterie.partner.soap.generated.SearchTripsRequest;
import com.billetterie.partner.soap.generated.SearchTripsResponse;
import com.billetterie.partner.soap.generated.StatutType;
import com.billetterie.partner.soap.generated.TrajetType;
import com.billetterie.partner.soap.generated.VoyageurType;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import javax.xml.datatype.DatatypeConfigurationException;
import javax.xml.datatype.DatatypeFactory;
import javax.xml.datatype.XMLGregorianCalendar;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.ws.client.WebServiceClientException;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.soap.client.core.SoapActionCallback;

@Component
public class PartnerSoapClient {

    private static final String SOAP_NAMESPACE = "http://billetterie.example/partner/v1/";

    private final WebServiceTemplate webServiceTemplate;
    private final String endpointUrl;

    public PartnerSoapClient(
            WebServiceTemplate webServiceTemplate,
            @Value("${soap.partner.endpoint-url:http://localhost:8084/ws/partner}") String endpointUrl) {
        this.webServiceTemplate = webServiceTemplate;
        this.endpointUrl = endpointUrl;
    }

    public List<PartnerTripData> searchTrips(String origin, String destination, LocalDate date) {
        SearchTripsRequest request = new SearchTripsRequest();
        request.setOrigine(origin);
        request.setDestination(destination);
        request.setDate(toXmlDate(date));

        try {
            Object response = webServiceTemplate.marshalSendAndReceive(
                    endpointUrl,
                    request,
                    new SoapActionCallback(SOAP_NAMESPACE + "SearchTrips"));
            if (!(response instanceof SearchTripsResponse tripsResponse)) {
                throw new DownstreamServiceException("Réponse SearchTrips invalide");
            }
            return tripsResponse.getTrajets().stream().map(this::toPartnerTrip).toList();
        } catch (WebServiceClientException exception) {
            throw new DownstreamServiceException("Le service partenaire ne répond pas à SearchTrips", exception);
        }
    }

    public PartnerBookingResult confirmBooking(
            String tripId,
            String reservationId,
            int numberOfPlaces,
            TravelerProfile traveler) {
        ConfirmBookingRequest request = new ConfirmBookingRequest();
        request.setTrajetId(tripId);
        request.setReservationId(reservationId);
        request.setNbPlaces(numberOfPlaces);

        VoyageurType passenger = new VoyageurType();
        passenger.setNom(requirePassengerName(traveler.getLastName(), "nom"));
        passenger.setPrenom(requirePassengerName(traveler.getFirstName(), "prenom"));
        passenger.setEmail(traveler.getEmail());
        passenger.setTelephone(traveler.getPhone());
        request.setVoyageur(passenger);

        try {
            Object response = webServiceTemplate.marshalSendAndReceive(
                    endpointUrl,
                    request,
                    new SoapActionCallback(SOAP_NAMESPACE + "ConfirmBooking"));
            if (!(response instanceof ConfirmBookingResponse bookingResponse)
                    || bookingResponse.getStatut() != StatutType.CONFIRMEE
                    || bookingResponse.getPartnerRef() == null
                    || bookingResponse.getPartnerRef().isBlank()) {
                throw new DownstreamServiceException("Réponse ConfirmBooking invalide ou non confirmée");
            }
            return new PartnerBookingResult(
                    bookingResponse.getPartnerRef(),
                    bookingResponse.getStatut().value(),
                    bookingResponse.getMessage());
        } catch (WebServiceClientException exception) {
            throw new DownstreamServiceException("Le service partenaire a refusé ConfirmBooking", exception);
        }
    }

    public void cancelBooking(String partnerReference) {
        CancelBookingRequest request = new CancelBookingRequest();
        request.setPartnerRef(partnerReference);

        try {
            Object response = webServiceTemplate.marshalSendAndReceive(
                    endpointUrl,
                    request,
                    new SoapActionCallback(SOAP_NAMESPACE + "CancelBooking"));
            if (!(response instanceof CancelBookingResponse cancelResponse)
                    || cancelResponse.getStatut() != StatutType.ANNULEE) {
                throw new DownstreamServiceException("Réponse CancelBooking invalide ou non annulée");
            }
        } catch (WebServiceClientException exception) {
            throw new DownstreamServiceException("Le service partenaire ne peut pas annuler la réservation", exception);
        }
    }

    private PartnerTripData toPartnerTrip(TrajetType trip) {
        if (trip.getId() == null || trip.getCodePartenaire() == null
                || trip.getDepartAt() == null || trip.getArriveeAt() == null
                || trip.getPrix() == null || trip.getPlacesDisponibles() < 0
                || trip.getTypeVehicule() == null) {
            throw new DownstreamServiceException("Le partenaire a retourné un trajet incomplet");
        }
        return new PartnerTripData(
                trip.getId(),
                trip.getCodePartenaire(),
                trip.getOrigine(),
                trip.getDestination(),
                toOffsetDateTime(trip.getDepartAt()),
                toOffsetDateTime(trip.getArriveeAt()),
                trip.getPrix(),
                trip.getPlacesDisponibles(),
                trip.getTypeVehicule().value());
    }

    private XMLGregorianCalendar toXmlDate(LocalDate date) {
        try {
            return DatatypeFactory.newInstance().newXMLGregorianCalendarDate(
                    date.getYear(),
                    date.getMonthValue(),
                    date.getDayOfMonth(),
                    javax.xml.datatype.DatatypeConstants.FIELD_UNDEFINED);
        } catch (DatatypeConfigurationException exception) {
            throw new IllegalStateException("Impossible de créer une date XML", exception);
        }
    }

    private OffsetDateTime toOffsetDateTime(XMLGregorianCalendar value) {
        return value.toGregorianCalendar(TimeZone.getTimeZone("UTC"), Locale.ROOT, null)
                .toInstant()
                .atOffset(ZoneOffset.UTC);
    }

    private String requirePassengerName(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new BookingException(HttpStatus.BAD_REQUEST,
                    "Le JWT doit contenir le claim " + field + " pour confirmer auprès du partenaire");
        }
        return value;
    }
}
