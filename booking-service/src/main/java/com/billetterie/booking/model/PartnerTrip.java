package com.billetterie.booking.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Entity
@Table(name = "partner_trips")
public class PartnerTrip {

    @Id
    @Column(name = "trajet_id", nullable = false, length = 128)
    private String id;

    @Column(name = "code_partenaire", nullable = false, length = 128)
    private String partnerCode;

    @Column(name = "origine", nullable = false, length = 120)
    private String origin;

    @Column(name = "destination", nullable = false, length = 120)
    private String destination;

    @Column(name = "depart_at", nullable = false)
    private OffsetDateTime departureAt;

    @Column(name = "arrivee_at", nullable = false)
    private OffsetDateTime arrivalAt;

    @Column(name = "prix", nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(name = "places_partenaire", nullable = false)
    private int partnerAvailablePlaces;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected PartnerTrip() {
    }

    public PartnerTrip(
            String id,
            String partnerCode,
            String origin,
            String destination,
            OffsetDateTime departureAt,
            OffsetDateTime arrivalAt,
            BigDecimal price,
            int partnerAvailablePlaces) {
        this.id = id;
        refresh(partnerCode, origin, destination, departureAt, arrivalAt, price, partnerAvailablePlaces);
    }

    public void refresh(
            String partnerCode,
            String origin,
            String destination,
            OffsetDateTime departureAt,
            OffsetDateTime arrivalAt,
            BigDecimal price,
            int partnerAvailablePlaces) {
        this.partnerCode = partnerCode;
        this.origin = origin;
        this.destination = destination;
        this.departureAt = departureAt;
        this.arrivalAt = arrivalAt;
        this.price = price;
        this.partnerAvailablePlaces = partnerAvailablePlaces;
    }

    public String getId() {
        return id;
    }

    public String getPartnerCode() {
        return partnerCode;
    }

    public String getOrigin() {
        return origin;
    }

    public String getDestination() {
        return destination;
    }

    public OffsetDateTime getDepartureAt() {
        return departureAt;
    }

    public OffsetDateTime getArrivalAt() {
        return arrivalAt;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public int getPartnerAvailablePlaces() {
        return partnerAvailablePlaces;
    }
}
