package com.billetterie.booking.integration.grpc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.billetterie.booking.api.BookingException;
import com.billetterie.place.grpc.HoldPlacesRequest;
import com.billetterie.place.grpc.PlaceServiceGrpc;
import io.grpc.Status;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

class PlaceInventoryClientTest {

    @Test
    void exhaustedInventoryIsMappedToHttpConflict() {
        PlaceServiceGrpc.PlaceServiceBlockingStub stub = mock(PlaceServiceGrpc.PlaceServiceBlockingStub.class);
        when(stub.withDeadlineAfter(anyLong(), eq(TimeUnit.MILLISECONDS))).thenReturn(stub);
        when(stub.holdPlaces(any(HoldPlacesRequest.class)))
                .thenThrow(Status.RESOURCE_EXHAUSTED.asRuntimeException());
        PlaceInventoryClient client = new PlaceInventoryClient();
        ReflectionTestUtils.setField(client, "placeService", stub);
        ReflectionTestUtils.setField(client, "callTimeoutMillis", 2000L);

        BookingException exception = assertThrows(
                BookingException.class,
                () -> client.holdPlaces("trip-1", "reservation-1", 2));

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
    }
}
