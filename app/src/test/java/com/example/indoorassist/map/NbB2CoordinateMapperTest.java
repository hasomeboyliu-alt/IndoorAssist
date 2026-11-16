package com.example.indoorassist.map;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class NbB2CoordinateMapperTest {
    private final NbB2CoordinateMapper mapper = new NbB2CoordinateMapper();

    @Test
    public void mapsSuppliedSvgViewBoxCornersWithoutAxisFlip() {
        assertEquals(0.0, mapper.toImageX(-2.0, 3104), 0.001);
        assertEquals(0.0, mapper.toImageY(-8.0, 912), 0.001);
        assertEquals(3104.0, mapper.toImageX(95.0, 3104), 0.001);
        assertEquals(912.0, mapper.toImageY(20.5, 912), 0.001);
    }

    @Test
    public void mapsNorthWestOriginToItsSvgPixelCoordinate() {
        assertEquals(64.0, mapper.toImageX(0.0, 3104), 0.001);
        assertEquals(256.0, mapper.toImageY(0.0, 912), 0.001);
        assertEquals(0.0, mapper.toMapX(64.0, 3104), 0.001);
        assertEquals(0.0, mapper.toMapY(256.0, 912), 0.001);
    }
}
