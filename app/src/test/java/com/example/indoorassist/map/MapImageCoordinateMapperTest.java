package com.example.indoorassist.map;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class MapImageCoordinateMapperTest {
    private final MapImageCoordinateMapper mapper = new MapImageCoordinateMapper(-2.0, -5.5, 97.0, 22.0);

    @Test
    public void svgViewBoxMapsToImageBoundsWithoutStretchingCoordinates() {
        assertEquals(0.0, mapper.toImageX(-2.0, 2048), 0.001);
        assertEquals(2048.0, mapper.toImageX(95.0, 2048), 0.001);
        assertEquals(0.0, mapper.toImageY(-5.5, 465), 0.001);
        assertEquals(465.0, mapper.toImageY(16.5, 465), 0.001);
    }

    @Test
    public void westElevatorAndWaterUseTheSameCoordinateSpaceAsSourceSvg() {
        assertEquals(42.23, mapper.toImageX(0.0, 2048), 0.01);
        assertEquals(152.18, mapper.toImageY(1.7, 465), 0.01);
        assertEquals(1960.17, mapper.toImageX(90.84, 2048), 0.01);
        assertEquals(164.55, mapper.toImageY(2.285, 465), 0.01);
    }

    @Test
    public void northPillarCorridorRouteUsesTheSameMapCoordinatesAsTheFloorPlan() {
        assertEquals(152.18, mapper.toImageY(1.7, 465), 0.01);
        assertEquals(73.90, mapper.toImageX(1.5, 2048), 0.01);
        assertEquals(1465.27, mapper.toImageX(67.4, 2048), 0.01);
        assertEquals(1929.76, mapper.toImageX(89.4, 2048), 0.01);
    }
}
