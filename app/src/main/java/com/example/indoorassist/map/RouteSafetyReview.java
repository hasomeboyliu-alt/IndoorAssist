package com.example.indoorassist.map;

/** Describes a geometry check only; it does not certify that a route is safe to walk. */
public class RouteSafetyReview {
    private final double minimumClearanceMeters;
    private final String nearestObstacle;

    public RouteSafetyReview(double minimumClearanceMeters, String nearestObstacle) {
        this.minimumClearanceMeters = minimumClearanceMeters;
        this.nearestObstacle = nearestObstacle;
    }

    public double getMinimumClearanceMeters() {
        return minimumClearanceMeters;
    }

    public String getNearestObstacle() {
        return nearestObstacle;
    }

    public boolean meetsPreliminaryClearance(double clearanceMeters) {
        return minimumClearanceMeters >= clearanceMeters;
    }
}
