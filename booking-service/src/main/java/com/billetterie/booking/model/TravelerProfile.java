package com.billetterie.booking.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "travelers")
public class TravelerProfile {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    @Column(name = "nom", length = 50)
    private String lastName;

    @Column(name = "prenom", length = 50)
    private String firstName;

    @Column(name = "email", nullable = false, length = 255)
    private String email;

    @Column(name = "telephone", length = 32)
    private String phone;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected TravelerProfile() {
    }

    public TravelerProfile(
            UUID userId,
            String lastName,
            String firstName,
            String email,
            String phone,
            Instant createdAt) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.lastName = lastName;
        this.firstName = firstName;
        this.email = email;
        this.phone = phone;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getLastName() {
        return lastName;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public void fillMissingDetails(String lastName, String firstName, String phone) {
        if (this.lastName == null) {
            this.lastName = lastName;
        }
        if (this.firstName == null) {
            this.firstName = firstName;
        }
        if (this.phone == null) {
            this.phone = phone;
        }
    }
}
