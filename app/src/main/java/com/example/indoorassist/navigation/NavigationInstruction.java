package com.example.indoorassist.navigation;

public class NavigationInstruction {
    public enum Type {
        START, STRAIGHT, TURN_LEFT, TURN_RIGHT, U_TURN, ARRIVED
    }

    private final Type type;
    private final String fromNodeId;
    private final String toNodeId;
    private final double distanceMeters;
    private final String message;

    public NavigationInstruction(Type type, String fromNodeId, String toNodeId,
                                 double distanceMeters, String message) {
        this.type = type;
        this.fromNodeId = fromNodeId;
        this.toNodeId = toNodeId;
        this.distanceMeters = distanceMeters;
        this.message = message;
    }

    public Type getType() { return type; }
    public String getFromNodeId() { return fromNodeId; }
    public String getToNodeId() { return toNodeId; }
    public double getDistanceMeters() { return distanceMeters; }
    public String getMessage() { return message; }
}
