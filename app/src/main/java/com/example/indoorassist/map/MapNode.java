package com.example.indoorassist.map;

import androidx.annotation.NonNull;

/**
 * Represents a node in the indoor map.
 * Coordinates are in meters.
 */
public class MapNode {
    private final String id;
    private final String name;
    private final double x;
    private final double y;
    private final int floor;
    private final String type;

    public MapNode(String id, String name, double x, double y, int floor, String type) {
        this.id = id;
        this.name = name;
        this.x = x;
        this.y = y;
        this.floor = floor;
        this.type = type;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public int getFloor() {
        return floor;
    }

    public String getType() {
        return type;
    }

    @NonNull
    @Override
    public String toString() {
        return name;
    }
}
