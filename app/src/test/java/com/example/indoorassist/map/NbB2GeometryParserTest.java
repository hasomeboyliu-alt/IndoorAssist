package com.example.indoorassist.map;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class NbB2GeometryParserTest {
    @Test
    public void preservesCoordinateConventionAndBlockedStairGeometryWithoutCreatingRoutes()
            throws Exception {
        NbB2GeometryData data = new NbB2GeometryParser().parse(sampleGeometryJson());

        assertEquals("m", data.getMetadata().getUnit());
        assertEquals("北側主牆與西牆交角 (0,0)", data.getMetadata().getOrigin());
        assertEquals("向東為正", data.getMetadata().getXDirection());
        assertEquals("向南為正", data.getMetadata().getYDirection());
        assertEquals(3, data.getFloorBoundary().size());
        assertEquals(-3.35, data.getFloorBoundary().get(1).getY(), 0.001);
        assertEquals(1, data.getPillars().size());
        assertEquals(1, data.getZones().size());
        assertEquals("blocked", data.getZones().get(0).getKind());
        assertEquals(1, data.getOpenings().size());
        assertTrue(data.getOpenings().get(0).isApproximate());
        assertEquals(1, data.getBarriers().size());
        assertFalse(data.getRawJson().isEmpty());
    }

    private String sampleGeometryJson() {
        return "{"
                + "\"meta\":{\"unit\":\"m\",\"origin\":\"北側主牆與西牆交角 (0,0)\","
                + "\"x\":\"向東為正\",\"y\":\"向南為正\",\"test_floor\":\"B2\"},"
                + "\"floor\":[[0,0],[74,-3.35],[92.3,2]],"
                + "\"pillars\":[{\"id\":\"P1\",\"x\":3.4,\"y\":3,\"w\":0.9,\"h\":0.7}],"
                + "\"zones\":[{\"id\":\"block_w\",\"name\":\"不可通行樓梯\",\"kind\":\"blocked\","
                + "\"x\":16.83,\"y\":4.5,\"w\":8.83,\"h\":2.5}],"
                + "\"openings\":[{\"name\":\"男廁\",\"kind\":\"wc\",\"a\":[88.3,0],\"b\":[90,0],\"approx\":true}],"
                + "\"barriers\":[{\"name\":\"玻璃扶手\",\"kind\":\"glass_rail\",\"a\":[35.75,11.26],\"b\":[35.75,13.96]}]"
                + "}";
    }
}
