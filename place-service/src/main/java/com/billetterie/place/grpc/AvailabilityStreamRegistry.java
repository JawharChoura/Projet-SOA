package com.billetterie.place.grpc;

import com.billetterie.place.service.PlaceInventoryService.AvailabilityChange;
import com.billetterie.place.service.PlaceInventoryService.AvailabilitySnapshot;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.ServerCallStreamObserver;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class AvailabilityStreamRegistry {

    private static final Logger logger = LoggerFactory.getLogger(AvailabilityStreamRegistry.class);

    private final ConcurrentHashMap<String, Set<Subscriber>> subscribersByTrip = new ConcurrentHashMap<>();
    private final Clock clock;

    public AvailabilityStreamRegistry(Clock clock) {
        this.clock = clock;
    }

    public void subscribe(
            String tripId,
            ServerCallStreamObserver<AvailabilityUpdate> observer,
            java.util.function.Supplier<AvailabilitySnapshot> snapshotSupplier) {
        Subscriber subscriber = new Subscriber(tripId, observer);
        Set<Subscriber> subscribers = subscribersByTrip.computeIfAbsent(
                tripId, ignored -> ConcurrentHashMap.newKeySet());
        subscribers.add(subscriber);
        observer.setOnCancelHandler(() -> remove(subscriber));

        try {
            subscriber.initialize(toUpdate(snapshotSupplier.get(), "SNAPSHOT"));
        } catch (StatusRuntimeException exception) {
            remove(subscriber);
            observer.onError(exception);
        }
    }

    public void publish(AvailabilityChange change) {
        AvailabilityUpdate update = AvailabilityUpdate.newBuilder()
                .setTrajetId(change.tripId())
                .setPlacesDisponibles(change.availablePlaces())
                .setTimestampMs(clock.millis())
                .setEventType(change.eventType())
                .setVersion(change.version())
                .build();
        publishToSubscribers(change.tripId(), update);
    }

    public void publishHeartbeat(AvailabilitySnapshot snapshot) {
        publishToSubscribers(snapshot.tripId(), toUpdate(snapshot, "HEARTBEAT"));
    }

    public Set<String> activeTripIds() {
        return subscribersByTrip.entrySet().stream()
                .filter(entry -> !entry.getValue().isEmpty())
                .map(java.util.Map.Entry::getKey)
                .collect(Collectors.toUnmodifiableSet());
    }

    private AvailabilityUpdate toUpdate(AvailabilitySnapshot snapshot, String eventType) {
        if (!snapshot.exists()) {
            throw Status.NOT_FOUND.withDescription("Trajet introuvable").asRuntimeException();
        }
        return AvailabilityUpdate.newBuilder()
                .setTrajetId(snapshot.tripId())
                .setPlacesDisponibles(snapshot.availablePlaces())
                .setTimestampMs(clock.millis())
                .setEventType(eventType)
                .setVersion(snapshot.version())
                .build();
    }

    private void publishToSubscribers(String tripId, AvailabilityUpdate update) {
        Set<Subscriber> subscribers = subscribersByTrip.get(tripId);
        if (subscribers == null) {
            return;
        }
        subscribers.forEach(subscriber -> subscriber.emit(update));
    }

    private void remove(Subscriber subscriber) {
        Set<Subscriber> subscribers = subscribersByTrip.get(subscriber.tripId);
        if (subscribers != null) {
            subscribers.remove(subscriber);
        }
    }

    private final class Subscriber {
        private final String tripId;
        private final ServerCallStreamObserver<AvailabilityUpdate> observer;
        private final List<AvailabilityUpdate> pending = new ArrayList<>();
        private boolean initialized;
        private long lastVersion = -1;

        private Subscriber(String tripId, ServerCallStreamObserver<AvailabilityUpdate> observer) {
            this.tripId = tripId;
            this.observer = observer;
        }

        private synchronized void initialize(AvailabilityUpdate initial) {
            if (observer.isCancelled()) {
                remove(this);
                return;
            }
            send(initial);
            initialized = true;
            for (AvailabilityUpdate update : pending) {
                send(update);
            }
            pending.clear();
        }

        private synchronized void emit(AvailabilityUpdate update) {
            if (observer.isCancelled()) {
                remove(this);
                return;
            }
            if (!initialized) {
                pending.add(update);
                return;
            }
            send(update);
        }

        private void send(AvailabilityUpdate update) {
            if (update.getVersion() < lastVersion || observer.isCancelled()) {
                return;
            }
            try {
                observer.onNext(update);
                lastVersion = Math.max(lastVersion, update.getVersion());
            } catch (StatusRuntimeException exception) {
                logger.debug("Removing cancelled availability stream for trip {}", tripId, exception);
                remove(this);
            }
        }
    }
}
