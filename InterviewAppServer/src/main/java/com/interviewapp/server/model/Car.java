package com.interviewapp.server.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.Objects;

/**
 * Car entity – one physical car in the rental fleet.
 *
 * <p>The car row is also the lock target for pessimistic locking: every
 * operation that creates or changes a rental for this car first locks it
 * (see {@code CarRepository#findByIdForUpdate}).
 */
@Entity
@Table(name = "cars")
public class Car {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 10)
    private CarType type;

    @Column(name = "license_plate", nullable = false, unique = true, length = 20)
    private String licensePlate;

    // ----------------------------------------------------------------
    // Constructors
    // ----------------------------------------------------------------

    /** For JPA only. */
    protected Car() {
    }

    public Car(CarType type, String licensePlate) {
        this.type = Objects.requireNonNull(type);
        this.licensePlate = Objects.requireNonNull(licensePlate);
    }

    // ----------------------------------------------------------------
    // Getters
    // ----------------------------------------------------------------

    public Long getId() {
        return id;
    }

    public CarType getType() {
        return type;
    }

    public String getLicensePlate() {
        return licensePlate;
    }

    // ----------------------------------------------------------------
    // toString
    // ----------------------------------------------------------------

    @Override
    public String toString() {
        return "Car{id=" + id + ", type=" + type + ", licensePlate='" + licensePlate + "'}";
    }
}
