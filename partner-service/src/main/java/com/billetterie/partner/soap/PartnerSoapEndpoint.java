package com.billetterie.partner.soap;

import com.billetterie.partner.model.PartnerBooking;
import com.billetterie.partner.model.PartnerTrip;
import com.billetterie.partner.service.PartnerBusinessService;
import com.billetterie.partner.soap.generated.CancelBookingRequest;
import com.billetterie.partner.soap.generated.CancelBookingResponse;
import com.billetterie.partner.soap.generated.ConfirmBookingRequest;
import com.billetterie.partner.soap.generated.ConfirmBookingResponse;
import com.billetterie.partner.soap.generated.SearchTripsRequest;
import com.billetterie.partner.soap.generated.SearchTripsResponse;
import com.billetterie.partner.soap.generated.StatutType;
import com.billetterie.partner.soap.generated.TrajetType;
import com.billetterie.partner.soap.generated.VoyageurType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.GregorianCalendar;
import javax.xml.datatype.DatatypeConfigurationException;
import javax.xml.datatype.DatatypeFactory;
import javax.xml.datatype.XMLGregorianCalendar;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;

@Endpoint
public class PartnerSoapEndpoint {

    private static final String NAMESPACE = "http://billetterie.example/partner/v1";
    private final PartnerBusinessService partnerService;
    private final DatatypeFactory datatypeFactory;

    public PartnerSoapEndpoint(PartnerBusinessService partnerService) {
        this.partnerService = partnerService;
        try {
            this.datatypeFactory = DatatypeFactory.newInstance();
        } catch (DatatypeConfigurationException exception) {
            throw new IllegalStateException("Impossible de configurer les types XML", exception);
        }
    }

    @PayloadRoot(namespace = NAMESPACE, localPart = "SearchTripsRequest")
    @ResponsePayload
    public SearchTripsResponse searchTrips(@RequestPayload SearchTripsRequest request) {
        if (request.getDate() == null) {
            throw new InvalidDateSoapException("La date du trajet est obligatoire", "");
        }
        LocalDate date = request.getDate().toGregorianCalendar().toZonedDateTime().toLocalDate();
        SearchTripsResponse response = new SearchTripsResponse();
        partnerService.searchTrips(request.getOrigine(), request.getDestination(), date)
                .stream()
                .map(this::toSoapTrip)
                .forEach(response.getTrajets()::add);
        return response;
    }

    @PayloadRoot(namespace = NAMESPACE, localPart = "ConfirmBookingRequest")
    @ResponsePayload
    public ConfirmBookingResponse confirmBooking(@RequestPayload ConfirmBookingRequest request) {
        VoyageurType traveler = request.getVoyageur();
        if (traveler == null) {
            throw new InvalidPartnerRequestException("voyageur est obligatoire");
        }
        PartnerBooking booking = partnerService.confirmBooking(
                request.getTrajetId(),
                request.getReservationId(),
                request.getNbPlaces(),
                traveler.getNom(),
                traveler.getPrenom(),
                traveler.getEmail(),
                traveler.getTelephone());
        ConfirmBookingResponse response = new ConfirmBookingResponse();
        response.setPartnerRef(booking.getPartnerReference());
        response.setStatut(StatutType.CONFIRMEE);
        response.setMessage("Réservation confirmée chez le partenaire");
        return response;
    }

    @PayloadRoot(namespace = NAMESPACE, localPart = "CancelBookingRequest")
    @ResponsePayload
    public CancelBookingResponse cancelBooking(@RequestPayload CancelBookingRequest request) {
        partnerService.cancelBooking(request.getPartnerRef());
        CancelBookingResponse response = new CancelBookingResponse();
        response.setStatut(StatutType.ANNULEE);
        response.setPenalite(BigDecimal.ZERO);
        response.setMessage("Réservation annulée sans pénalité en mode simulé");
        return response;
    }

    private TrajetType toSoapTrip(PartnerTrip trip) {
        TrajetType response = new TrajetType();
        response.setId(trip.getId());
        response.setCodePartenaire(trip.getPartnerCode());
        response.setOrigine(trip.getOrigin());
        response.setDestination(trip.getDestination());
        response.setTypeVehicule(
                com.billetterie.partner.soap.generated.TypeVehicule.fromValue(trip.getVehicleType().name()));
        response.setDepartAt(toXmlDateTime(trip.getDepartureAt()));
        response.setArriveeAt(toXmlDateTime(trip.getArrivalAt()));
        response.setPrix(trip.getPrice());
        response.setPlacesDisponibles(trip.getAvailablePlaces());
        return response;
    }

    private XMLGregorianCalendar toXmlDateTime(OffsetDateTime dateTime) {
        GregorianCalendar calendar = GregorianCalendar.from(dateTime.toInstant().atZone(ZoneOffset.UTC));
        return datatypeFactory.newXMLGregorianCalendar(calendar);
    }
}
