package com.billetterie.place.grpc;

import com.billetterie.place.service.PlaceInventoryService;
import com.billetterie.place.service.PlaceInventoryService.AvailabilitySnapshot;
import com.billetterie.place.service.PlaceInventoryService.HoldResult;
import com.billetterie.place.service.PlaceInventoryService.OperationResult;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.ServerCallStreamObserver;
import io.grpc.stub.StreamObserver;
import java.util.function.Supplier;
import net.devh.boot.grpc.server.service.GrpcService;

@GrpcService
public class PlaceGrpcService extends PlaceServiceGrpc.PlaceServiceImplBase {

    private final PlaceInventoryService placeInventoryService;
    private final AvailabilityStreamRegistry streamRegistry;

    public PlaceGrpcService(
            PlaceInventoryService placeInventoryService,
            AvailabilityStreamRegistry streamRegistry) {
        this.placeInventoryService = placeInventoryService;
        this.streamRegistry = streamRegistry;
    }

    @Override
    public void initializeTrip(InitializeTripRequest request, StreamObserver<GetAvailabilityResponse> observer) {
        unary(observer, () -> {
            AvailabilitySnapshot snapshot = placeInventoryService.initializeTrip(
                    request.getTrajetId(), request.getCapaciteTotale());
            streamRegistry.publish(new PlaceInventoryService.AvailabilityChange(
                    snapshot.tripId(), snapshot.availablePlaces(), snapshot.version(), "INITIALIZE"));
            return availabilityResponse(snapshot);
        });
    }

    @Override
    public void getAvailability(GetAvailabilityRequest request, StreamObserver<GetAvailabilityResponse> observer) {
        unary(observer, () -> availabilityResponse(placeInventoryService.getAvailability(request.getTrajetId())));
    }

    @Override
    public void holdPlaces(HoldPlacesRequest request, StreamObserver<HoldPlacesResponse> observer) {
        unary(observer, () -> {
            HoldResult result = placeInventoryService.holdPlaces(
                    request.getTrajetId(), request.getReservationId(), request.getNbPlaces());
            if (result.changed()) {
                streamRegistry.publish(new PlaceInventoryService.AvailabilityChange(
                        result.tripId(), result.availablePlaces(), result.version(), "HOLD"));
            }
            return HoldPlacesResponse.newBuilder()
                    .setSuccess(true)
                    .setMessage(result.message())
                    .setPlacesDisponibles(result.availablePlaces())
                    .setHoldId(result.holdId())
                    .setExpiresAtMs(result.expiresAtMillis())
                    .build();
        });
    }

    @Override
    public void confirmHold(ConfirmHoldRequest request, StreamObserver<ConfirmHoldResponse> observer) {
        unary(observer, () -> {
            OperationResult result = placeInventoryService.confirmHold(request.getReservationId());
            publishIfChanged(result);
            failIfNeeded(result);
            return ConfirmHoldResponse.newBuilder()
                    .setSuccess(result.success())
                    .setMessage(result.message())
                    .setPlacesDisponibles(result.availablePlaces())
                    .build();
        });
    }

    @Override
    public void releasePlaces(ReleasePlacesRequest request, StreamObserver<ReleasePlacesResponse> observer) {
        unary(observer, () -> {
            OperationResult result = placeInventoryService.releasePlaces(request.getReservationId());
            publishIfChanged(result);
            failIfNeeded(result);
            return ReleasePlacesResponse.newBuilder()
                    .setSuccess(result.success())
                    .setMessage(result.message())
                    .setPlacesDisponibles(result.availablePlaces())
                    .build();
        });
    }

    @Override
    public void watchAvailability(
            WatchAvailabilityRequest request,
            StreamObserver<AvailabilityUpdate> observer) {
        if (request.getTrajetId().isBlank()) {
            observer.onError(Status.INVALID_ARGUMENT
                    .withDescription("trajet_id est obligatoire").asRuntimeException());
            return;
        }
        if (!(observer instanceof ServerCallStreamObserver<?> serverObserver)) {
            observer.onError(Status.INTERNAL
                    .withDescription("Le streaming gRPC nécessite un observer serveur").asRuntimeException());
            return;
        }
        @SuppressWarnings("unchecked")
        ServerCallStreamObserver<AvailabilityUpdate> typedObserver =
                (ServerCallStreamObserver<AvailabilityUpdate>) serverObserver;
        streamRegistry.subscribe(request.getTrajetId(), typedObserver,
                () -> placeInventoryService.getAvailability(request.getTrajetId()));
    }

    private GetAvailabilityResponse availabilityResponse(AvailabilitySnapshot snapshot) {
        return GetAvailabilityResponse.newBuilder()
                .setTrajetId(snapshot.tripId())
                .setCapaciteTotale(snapshot.totalCapacity())
                .setPlacesDisponibles(snapshot.availablePlaces())
                .setVersion(snapshot.version())
                .setExists(snapshot.exists())
                .build();
    }

    private void publishIfChanged(OperationResult result) {
        if (result.changed()) {
            streamRegistry.publish(new PlaceInventoryService.AvailabilityChange(
                    result.tripId(), result.availablePlaces(), result.version(), result.eventType()));
        }
    }

    private void failIfNeeded(OperationResult result) {
        if (result.errorCode() != null) {
            throw Status.fromCode(result.errorCode()).withDescription(result.message()).asRuntimeException();
        }
    }

    private <T> void unary(StreamObserver<T> observer, Supplier<T> operation) {
        try {
            observer.onNext(operation.get());
            observer.onCompleted();
        } catch (StatusRuntimeException exception) {
            observer.onError(exception);
        }
    }
}
