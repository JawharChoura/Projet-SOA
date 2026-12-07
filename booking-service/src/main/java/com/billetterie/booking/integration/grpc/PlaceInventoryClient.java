package com.billetterie.booking.integration.grpc;

import com.billetterie.booking.api.BookingException;
import com.billetterie.booking.api.DownstreamServiceException;
import com.billetterie.place.grpc.ConfirmHoldRequest;
import com.billetterie.place.grpc.GetAvailabilityRequest;
import com.billetterie.place.grpc.GetAvailabilityResponse;
import com.billetterie.place.grpc.HoldPlacesRequest;
import com.billetterie.place.grpc.HoldPlacesResponse;
import com.billetterie.place.grpc.InitializeTripRequest;
import com.billetterie.place.grpc.PlaceServiceGrpc;
import com.billetterie.place.grpc.ReleasePlacesRequest;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import java.util.concurrent.TimeUnit;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class PlaceInventoryClient {

    @GrpcClient("place-service")
    private PlaceServiceGrpc.PlaceServiceBlockingStub placeService;

    @Value("${grpc.call-timeout-ms:2000}")
    private long callTimeoutMillis;

    public GetAvailabilityResponse getAvailability(String tripId) {
        try {
            return stub().getAvailability(GetAvailabilityRequest.newBuilder()
                    .setTrajetId(tripId)
                    .build());
        } catch (StatusRuntimeException exception) {
            throw mapFailure("Lecture des places indisponible", exception);
        }
    }

    public GetAvailabilityResponse ensureInventory(String tripId, int initialCapacity) {
        GetAvailabilityResponse current = getAvailability(tripId);
        if (current.getExists()) {
            return current;
        }
        if (initialCapacity <= 0) {
            throw new BookingException(HttpStatus.CONFLICT, "Aucune place disponible pour ce trajet");
        }
        try {
            return stub().initializeTrip(InitializeTripRequest.newBuilder()
                    .setTrajetId(tripId)
                    .setCapaciteTotale(initialCapacity)
                    .build());
        } catch (StatusRuntimeException exception) {
            if (exception.getStatus().getCode() == Status.Code.ALREADY_EXISTS) {
                GetAvailabilityResponse initialized = getAvailability(tripId);
                if (initialized.getExists()) {
                    return initialized;
                }
            }
            throw mapFailure("Initialisation des places indisponible", exception);
        }
    }

    public HoldPlacesResponse holdPlaces(String tripId, String reservationId, int places) {
        try {
            return stub().holdPlaces(HoldPlacesRequest.newBuilder()
                    .setTrajetId(tripId)
                    .setReservationId(reservationId)
                    .setNbPlaces(places)
                    .build());
        } catch (StatusRuntimeException exception) {
            throw mapFailure("Impossible de retenir les places", exception);
        }
    }

    public void confirmHold(String reservationId) {
        try {
            stub().confirmHold(ConfirmHoldRequest.newBuilder()
                    .setReservationId(reservationId)
                    .build());
        } catch (StatusRuntimeException exception) {
            throw mapFailure("Impossible de confirmer la retenue", exception);
        }
    }

    public void releasePlaces(String reservationId) {
        try {
            stub().releasePlaces(ReleasePlacesRequest.newBuilder()
                    .setReservationId(reservationId)
                    .build());
        } catch (StatusRuntimeException exception) {
            throw mapFailure("Impossible de libérer les places", exception);
        }
    }

    private PlaceServiceGrpc.PlaceServiceBlockingStub stub() {
        return placeService.withDeadlineAfter(callTimeoutMillis, TimeUnit.MILLISECONDS);
    }

    private RuntimeException mapFailure(String message, StatusRuntimeException exception) {
        return switch (exception.getStatus().getCode()) {
            case RESOURCE_EXHAUSTED -> new BookingException(HttpStatus.CONFLICT, "Places insuffisantes");
            case NOT_FOUND -> new BookingException(HttpStatus.NOT_FOUND, "Trajet ou retenue introuvable");
            case INVALID_ARGUMENT -> new BookingException(HttpStatus.BAD_REQUEST, "Requête de réservation invalide");
            case ALREADY_EXISTS, FAILED_PRECONDITION ->
                    new BookingException(HttpStatus.CONFLICT, "La retenue n'est plus dans un état valide");
            default -> new DownstreamServiceException(message, exception);
        };
    }
}
