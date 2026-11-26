package com.interviewapp.server.model;

/**
 * Lifecycle state of a {@link Rental}.
 *
 * <pre>
 *   RESERVED ──book──▶ BOOKED
 *      │                 │
 *      └──cancel──▶ CANCELLED ◀──cancel (before pick-up)
 * </pre>
 */
public enum RentalStatus {

    /** Temporary hold while the customer decides; expires automatically. */
    RESERVED(CarStatus.RESERVED),

    /** Confirmed rental. */
    BOOKED(CarStatus.BOOKED),

    /** Cancelled by the customer; no longer blocks the car. Kept for the record. */
    CANCELLED(CarStatus.AVAILABLE);

    private final CarStatus carStatus;

    RentalStatus(CarStatus carStatus) {
        this.carStatus = carStatus;
    }

    /** The status a car has during a rental in this state. */
    public CarStatus toCarStatus() {
        return carStatus;
    }
}
