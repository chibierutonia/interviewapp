package com.interviewapp.server.model;

/**
 * The categories of cars offered by the rental company, with the number of
 * cars of each type in the fleet.
 */
public enum CarType {

    SEDAN(3),
    SUV(4),
    VAN(5);

    private final int fleetSize;

    CarType(int fleetSize) {
        this.fleetSize = fleetSize;
    }

    /** Number of cars of this type the company owns. */
    public int getFleetSize() {
        return fleetSize;
    }
}
