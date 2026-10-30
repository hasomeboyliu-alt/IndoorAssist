package com.example.indoorassist.map;

/**
 * Represents an edge between two nodes in the indoor map.
 */
public class MapEdge {
    private final String from;
    private final String to;
    private final double distance;
    private final String type;
    private final boolean accessible;
    private final boolean bidirectional;

    public MapEdge(String from, String to, double distance, String type, boolean accessible) {
        this(from, to, distance, type, accessible, true);
    }

    public MapEdge(String from, String to, double distance, boolean bidirectional) {
        this(from, to, distance, "path", true, bidirectional);
    }

    public MapEdge(String from, String to, double distance, String type, boolean accessible, boolean bidirectional) {
        this.from = from;
        this.to = to;
        this.distance = distance;
        this.type = type;
        this.accessible = accessible;
        this.bidirectional = bidirectional;
    }

    public String getFrom() {
        return from;
    }

    public String getTo() {
        return to;
    }

    public double getDistance() {
        return distance;
    }

    public String getType() {
        return type;
    }

    public boolean isAccessible() {
        return accessible;
    }

    public boolean isBidirectional() {
        return bidirectional;
    }
}
