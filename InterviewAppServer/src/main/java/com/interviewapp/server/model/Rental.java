package com.interviewapp.server.model;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Rental entity – a claim on one {@link Car} for a {@link RentalPeriod}.
 *
 * <p>A rental starts as {@link RentalStatus#RESERVED} (a hold of
 * {@link #RESERVATION_HOLD}) and becomes {@link RentalStatus#BOOKED} when the
 * customer submits their {@link BookingDetails} in time. Either can be
 * {@link RentalStatus#CANCELLED} (bookings only before pick-up). Expired
 * reservations and cancelled rentals no longer block the car.
 */
@Entity
@Table(name = "rentals")
public class Rental {

    /** How long a reservation holds the car before it expires. */
    public static final Duration RESERVATION_HOLD = Duration.ofMinutes(10);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "car_id", nullable = false)
    private Car car;

    @Column(name = "start_date_time", nullable = false)
    private LocalDateTime startDateTime;

    /** Exclusive end of the rental. */
    @Column(name = "end_date_time", nullable = false)
    private LocalDateTime endDateTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private RentalStatus status;

    /** When the reservation hold expires; {@code null} once booked. */
    @Column(name = "reserved_until")
    private LocalDateTime reservedUntil;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    /** When the rental was cancelled; {@code null} unless CANCELLED. */
    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    /** Set when booked. */
    @Embedded
    private Customer customer;

    /** Set when booked. */
    @Enumerated(EnumType.STRING)
    @Column(name = "payment_type", length = 20)
    private PaymentType paymentType;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "rental_extras", joinColumns = @JoinColumn(name = "rental_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "extra", nullable = false, length = 30)
    private Set<ExtraFeature> extras = new HashSet<>();

    // ----------------------------------------------------------------
    // Constructors / factory
    // ----------------------------------------------------------------

    /** For JPA only. */
    protected Rental() {
    }

    private Rental(Car car, RentalPeriod period, LocalDateTime now) {
        this.car = Objects.requireNonNull(car);
        this.startDateTime = period.start();
        this.endDateTime = period.end();
        this.status = RentalStatus.RESERVED;
        this.reservedUntil = now.plus(RESERVATION_HOLD);
        this.createdAt = now;
    }

    /**
     * Creates a new reservation (hold) of the car for the period.
     * The caller is responsible for ensuring the car is free for the period.
     */
    public static Rental reserve(Car car, RentalPeriod period, LocalDateTime now) {
        return new Rental(car, period, now);
    }

    // ----------------------------------------------------------------
    // Behaviour
    // ----------------------------------------------------------------

    /**
     * Confirms the reservation with the customer's booking details.
     *
     * @throws IllegalStateException if the rental is not a reservation (already booked or cancelled)
     *                               or the reservation has expired
     */
    public void book(LocalDateTime now, BookingDetails details) {
        Objects.requireNonNull(details);
        if (status != RentalStatus.RESERVED) {
            throw new IllegalStateException("Rental " + id + " is " + status + " and cannot be booked.");
        }
        if (isExpired(now)) {
            throw new IllegalStateException("Reservation " + id + " expired at " + reservedUntil + ".");
        }
        status = RentalStatus.BOOKED;
        reservedUntil = null;
        customer = details.customer();
        paymentType = details.paymentType();
        extras.clear();
        extras.addAll(details.extras());
    }

    /**
     * Cancels the reservation or booking, releasing the car for its period.
     * Reservations can always be cancelled; bookings only before pick-up.
     *
     * @throws IllegalStateException if already cancelled, or a booking whose rental has started
     */
    public void cancel(LocalDateTime now) {
        if (!isCancellable(now)) {
            throw new IllegalStateException(isCancelled()
                    ? "Rental " + id + " is already cancelled."
                    : "Rental " + id + " started at " + startDateTime + " and can no longer be cancelled.");
        }
        status = RentalStatus.CANCELLED;
        reservedUntil = null;
        cancelledAt = now;
    }

    /** Whether {@link #cancel} is allowed at the given time. */
    public boolean isCancellable(LocalDateTime now) {
        return switch (status) {
            case RESERVED -> true;
            case BOOKED -> startDateTime.isAfter(now);
            case CANCELLED -> false;
        };
    }

    public boolean isBooked() {
        return status == RentalStatus.BOOKED;
    }

    public boolean isCancelled() {
        return status == RentalStatus.CANCELLED;
    }

    /** A reservation whose hold has run out. Bookings and cancelled rentals never expire. */
    public boolean isExpired(LocalDateTime now) {
        return status == RentalStatus.RESERVED && !reservedUntil.isAfter(now);
    }

    /** Whether this rental currently blocks its car for its period. */
    public boolean isActive(LocalDateTime now) {
        return status == RentalStatus.BOOKED || (status == RentalStatus.RESERVED && !isExpired(now));
    }

    /** Time left on the reservation hold (zero once expired); empty for bookings. */
    public Optional<Duration> getHoldRemaining(LocalDateTime now) {
        if (status != RentalStatus.RESERVED) {
            return Optional.empty();
        }
        Duration remaining = Duration.between(now, reservedUntil);
        return Optional.of(remaining.isNegative() ? Duration.ZERO : remaining);
    }

    public RentalPeriod getPeriod() {
        return new RentalPeriod(startDateTime, (int) Duration.between(startDateTime, endDateTime).toDays());
    }

    // ----------------------------------------------------------------
    // Getters
    // ----------------------------------------------------------------

    public Long getId() {
        return id;
    }

    public Car getCar() {
        return car;
    }

    public LocalDateTime getStartDateTime() {
        return startDateTime;
    }

    public LocalDateTime getEndDateTime() {
        return endDateTime;
    }

    public RentalStatus getStatus() {
        return status;
    }

    public LocalDateTime getReservedUntil() {
        return reservedUntil;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getCancelledAt() {
        return cancelledAt;
    }

    public Customer getCustomer() {
        return customer;
    }

    public PaymentType getPaymentType() {
        return paymentType;
    }

    public Set<ExtraFeature> getExtras() {
        return Collections.unmodifiableSet(extras);
    }

    // ----------------------------------------------------------------
    // toString
    // ----------------------------------------------------------------

    @Override
    public String toString() {
        return "Rental{id=" + id + ", carId=" + (car == null ? null : car.getId())
                + ", start=" + startDateTime + ", end=" + endDateTime
                + ", status=" + status + ", reservedUntil=" + reservedUntil
                + ", paymentType=" + paymentType + ", extras=" + extras + "}";
    }
}
