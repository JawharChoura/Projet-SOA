package com.billetterie.booking.integration.soap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.billetterie.partner.soap.generated.SearchTripsRequest;
import com.billetterie.partner.soap.generated.SearchTripsResponse;
import com.billetterie.partner.soap.generated.TrajetType;
import com.billetterie.partner.soap.generated.TypeVehicule;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import javax.xml.datatype.DatatypeFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ws.client.core.WebServiceMessageCallback;
import org.springframework.ws.client.core.WebServiceTemplate;

@ExtendWith(MockitoExtension.class)
class PartnerSoapClientTest {

    @Mock
    private WebServiceTemplate webServiceTemplate;

    @Test
    void searchMapsPartnerSoapTripsToBookingData() throws Exception {
        TrajetType trip = new TrajetType();
        trip.setId("trip-1");
        trip.setCodePartenaire("partner-1");
        trip.setOrigine("Tunis");
        trip.setDestination("Sfax");
        trip.setTypeVehicule(TypeVehicule.TRAIN);
        trip.setDepartAt(DatatypeFactory.newInstance()
                .newXMLGregorianCalendar("2026-11-25T08:00:00Z"));
        trip.setArriveeAt(DatatypeFactory.newInstance()
                .newXMLGregorianCalendar("2026-11-25T11:00:00Z"));
        trip.setPrix(new BigDecimal("45.50"));
        trip.setPlacesDisponibles(10);
        SearchTripsResponse response = new SearchTripsResponse();
        response.getTrajets().add(trip);

        when(webServiceTemplate.marshalSendAndReceive(
                eq("http://partner.test/ws/partner"),
                any(SearchTripsRequest.class),
                any(WebServiceMessageCallback.class)))
                .thenReturn(response);
        PartnerSoapClient client = new PartnerSoapClient(webServiceTemplate, "http://partner.test/ws/partner");

        List<PartnerTripData> trips = client.searchTrips("Tunis", "Sfax", LocalDate.parse("2026-11-25"));

        assertEquals(1, trips.size());
        assertEquals("trip-1", trips.get(0).id());
        assertEquals(new BigDecimal("45.50"), trips.get(0).price());
        assertEquals("TRAIN", trips.get(0).vehicleType());
        assertEquals(OffsetDateTime.of(2026, 11, 25, 8, 0, 0, 0, ZoneOffset.UTC), trips.get(0).departureAt());
    }
}
