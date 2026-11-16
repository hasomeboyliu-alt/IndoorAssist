package com.example.indoorassist.map;

import java.util.Collections;
import java.util.List;

/** Immutable, non-routing representation of the supplied NB B2 geometry JSON. */
public final class NbB2GeometryData {
    public static final class Point {
        private final double x;
        private final double y;

        public Point(double x, double y) { this.x = x; this.y = y; }
        public double getX() { return x; }
        public double getY() { return y; }
    }
    public static final class Metadata {
        private final String unit;
        private final String origin;
        private final String xDirection;
        private final String yDirection;
        private final String testFloor;

        public Metadata(String unit, String origin, String xDirection, String yDirection, String testFloor) {
            this.unit = unit;
            this.origin = origin;
            this.xDirection = xDirection;
            this.yDirection = yDirection;
            this.testFloor = testFloor;
        }

        public String getUnit() { return unit; }
        public String getOrigin() { return origin; }
        public String getXDirection() { return xDirection; }
        public String getYDirection() { return yDirection; }
        public String getTestFloor() { return testFloor; }
    }

    public static final class Rectangle {
        private final String id;
        private final String name;
        private final String kind;
        private final double x;
        private final double y;
        private final double width;
        private final double height;
        private final String note;

        public Rectangle(String id, String name, String kind, double x, double y,
                         double width, double height, String note) {
            this.id = id;
            this.name = name;
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.note = note;
        }

        public String getId() { return id; }
        public String getName() { return name; }
        public String getKind() { return kind; }
        public double getX() { return x; }
        public double getY() { return y; }
        public double getWidth() { return width; }
        public double getHeight() { return height; }
        public String getNote() { return note; }
    }

    public static final class Segment {
        private final String name;
        private final String kind;
        private final double ax;
        private final double ay;
        private final double bx;
        private final double by;
        private final boolean approximate;
        private final String note;

        public Segment(String name, String kind, double ax, double ay, double bx, double by,
                       boolean approximate, String note) {
            this.name = name;
            this.kind = kind;
            this.ax = ax;
            this.ay = ay;
            this.bx = bx;
            this.by = by;
            this.approximate = approximate;
            this.note = note;
        }

        public String getName() { return name; }
        public String getKind() { return kind; }
        public double getAx() { return ax; }
        public double getAy() { return ay; }
        public double getBx() { return bx; }
        public double getBy() { return by; }
        public boolean isApproximate() { return approximate; }
        public String getNote() { return note; }
    }

    private final Metadata metadata;
    private final List<Point> floorBoundary;
    private final List<Rectangle> pillars;
    private final List<Rectangle> zones;
    private final List<Segment> openings;
    private final List<Segment> barriers;
    private final String rawJson;

    public NbB2GeometryData(Metadata metadata, List<Point> floorBoundary,
                            List<Rectangle> pillars, List<Rectangle> zones,
                            List<Segment> openings, List<Segment> barriers, String rawJson) {
        this.metadata = metadata;
        this.floorBoundary = Collections.unmodifiableList(floorBoundary);
        this.pillars = Collections.unmodifiableList(pillars);
        this.zones = Collections.unmodifiableList(zones);
        this.openings = Collections.unmodifiableList(openings);
        this.barriers = Collections.unmodifiableList(barriers);
        this.rawJson = rawJson;
    }

    public Metadata getMetadata() { return metadata; }
    public List<Point> getFloorBoundary() { return floorBoundary; }
    public List<Rectangle> getPillars() { return pillars; }
    public List<Rectangle> getZones() { return zones; }
    public List<Segment> getOpenings() { return openings; }
    public List<Segment> getBarriers() { return barriers; }
    public String getRawJson() { return rawJson; }
}
