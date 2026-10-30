package com.example.indoorassist.map;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class MapParserTest {
    @Test
    public void parseHomeTestMapReturnsExpectedNodesAndEdges() throws Exception {
        MapParser parser = new MapParser();
        MapData mapData = parser.parseMap(homeTestMapJson(), 1);

        assertEquals("home_test", mapData.getMapId());
        assertEquals(6.0, mapData.getMapSize().getWidth(), 0.001);
        assertEquals(8.0, mapData.getMapSize().getHeight(), 0.001);
        assertEquals("meter", mapData.getMapSize().getUnit());
        assertEquals("bottom_left", mapData.getCoordinateSystem().getOrigin());
        assertEquals(4, mapData.getNodes().size());
        assertEquals(3, mapData.getEdges().size());

        MapNode nodeA = mapData.getNodeById("A");
        assertNotNull(nodeA);
        assertEquals("入口", nodeA.getName());
        assertEquals(1.0, nodeA.getX(), 0.001);
        assertEquals(1.0, nodeA.getY(), 0.001);
    }

    @Test
    public void parseQrPointsReturnsQrToNodeMapping() throws Exception {
        MapParser parser = new MapParser();
        List<QrPoint> qrPoints = parser.parseQrPoints("{\"qrPoints\":[{\"qrId\":\"QR001\",\"nodeId\":\"A\"}]}");

        assertEquals(1, qrPoints.size());
        assertEquals("QR001", qrPoints.get(0).getQrId());
        assertEquals("A", qrPoints.get(0).getNodeId());
    }

    @Test
    public void parseMapEdgeKeepsBidirectionalFlag() throws Exception {
        MapParser parser = new MapParser();
        MapData mapData = parser.parseMap(homeTestMapJson(), 1);

        assertTrue(mapData.getEdges().get(0).isBidirectional());
    }

    private String homeTestMapJson() {
        return "{"
                + "\"mapId\":\"home_test\","
                + "\"mapSize\":{\"width\":6.0,\"height\":8.0,\"unit\":\"meter\"},"
                + "\"coordinateSystem\":{\"origin\":\"bottom_left\"},"
                + "\"nodes\":["
                + "{\"id\":\"A\",\"name\":\"入口\",\"x\":1.0,\"y\":1.0,\"type\":\"entrance\"},"
                + "{\"id\":\"B\",\"name\":\"走道\",\"x\":1.0,\"y\":3.0,\"type\":\"path\"},"
                + "{\"id\":\"C\",\"name\":\"客廳中央\",\"x\":3.0,\"y\":3.0,\"type\":\"path\"},"
                + "{\"id\":\"D\",\"name\":\"目的地\",\"x\":3.0,\"y\":7.0,\"type\":\"destination\"}"
                + "],"
                + "\"edges\":["
                + "{\"from\":\"A\",\"to\":\"B\",\"distance\":2.0,\"bidirectional\":true},"
                + "{\"from\":\"B\",\"to\":\"C\",\"distance\":2.0,\"bidirectional\":true},"
                + "{\"from\":\"C\",\"to\":\"D\",\"distance\":4.0,\"bidirectional\":true}"
                + "]"
                + "}";
    }
}
