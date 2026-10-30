package com.example.indoorassist.map;

public class MapSize {
    private final double width;
    private final double height;
    private final String unit;

    public MapSize(double width, double height, String unit) {
        this.width = width;
        this.height = height;
        this.unit = unit;
    }

    public double getWidth() {
        return width;
    }

    public double getHeight() {
        return height;
    }

    public String getUnit() {
        return unit;
    }
}
