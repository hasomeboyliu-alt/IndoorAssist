package com.example.indoorassist.map;

/**
 * The single NB B2 map-to-SVG coordinate mapping. SVG and map coordinates both use
 * +X east and +Y south, so this mapper deliberately does not flip either axis.
 */
public final class NbB2CoordinateMapper {
    public static final double VIEW_BOX_MIN_X = -2.0;
    public static final double VIEW_BOX_MIN_Y = -8.0;
    public static final double VIEW_BOX_WIDTH = 97.0;
    public static final double VIEW_BOX_HEIGHT = 28.5;

    public double toImageX(double mapX, double imageWidth) {
        return (mapX - VIEW_BOX_MIN_X) / VIEW_BOX_WIDTH * imageWidth;
    }

    public double toImageY(double mapY, double imageHeight) {
        return (mapY - VIEW_BOX_MIN_Y) / VIEW_BOX_HEIGHT * imageHeight;
    }

    public double toMapX(double imageX, double imageWidth) {
        return imageX / imageWidth * VIEW_BOX_WIDTH + VIEW_BOX_MIN_X;
    }

    public double toMapY(double imageY, double imageHeight) {
        return imageY / imageHeight * VIEW_BOX_HEIGHT + VIEW_BOX_MIN_Y;
    }
}
