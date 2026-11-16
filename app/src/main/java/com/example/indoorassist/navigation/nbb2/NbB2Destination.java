package com.example.indoorassist.navigation.nbb2;

/** Confirmed NB B2 destination. Coordinates remain in the supplied metre coordinate system. */
public final class NbB2Destination {
    public final String id, name, type, group;
    public final double x, y;
    public final boolean hazard;

    public NbB2Destination(String id, String name, String type, String group, double x, double y, boolean hazard) {
        this.id = id; this.name = name; this.type = type; this.group = group;
        this.x = x; this.y = y; this.hazard = hazard;
    }
}
