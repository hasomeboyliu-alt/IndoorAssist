package com.example.indoorassist.map;

/**
 * Converts NB 2F metre coordinates to the supplied floor-plan image pixels.
 * The bounds come directly from the complete route-preview base map viewBox="-2 -5.5 97 22".
 */
public final class MapImageCoordinateMapper {
    private final double minX;
    private final double minY;
    private final double widthMeters;
    private final double heightMeters;

    public MapImageCoordinateMapper(double minX, double minY, double widthMeters, double heightMeters) {
        this.minX = minX;
        this.minY = minY;
        this.widthMeters = widthMeters;
        this.heightMeters = heightMeters;
    }

    public double toImageX(double mapX, int imageWidth) {
        return (mapX - minX) / widthMeters * imageWidth;
    }

    public double toImageY(double mapY, int imageHeight) {
        return (mapY - minY) / heightMeters * imageHeight;
    }
}
