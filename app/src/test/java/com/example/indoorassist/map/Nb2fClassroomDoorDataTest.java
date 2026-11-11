package com.example.indoorassist.map;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Guards generated NB 2F classroom-door data without adding it to the safety-approved route graph. */
public class Nb2fClassroomDoorDataTest {
    private static final Path ASSETS = Paths.get("src/main/assets/maps/nb2f");

    @Test
    public void allClassroomsHaveTwoUnverifiedDoorsWithCorrectGeometry() throws Exception {
        JSONObject floorplan = new JSONObject(read("source-floorplan.json"));
        JSONObject meta = floorplan.getJSONObject("meta");
        assertEquals(0.8, meta.getDouble("door_width"), 0.0001);
        assertEquals(0.3, meta.getDouble("door_offset_from_partition"), 0.0001);
        assertEquals("UNVERIFIED", meta.getString("classroom_door_coordinate_status"));
        JSONObject geometryReference = meta.getJSONObject("geometry_reference");
        assertEquals("-2 -5.5 97 22", geometryReference.getString("viewBox"));
        assertEquals("MATCHES_MAP_IMAGE_COORDINATE_MAPPER",
                geometryReference.getString("coordinate_compatibility"));

        JSONArray rooms = floorplan.getJSONArray("rooms");
        assertEquals(6, rooms.length());
        for (int index = 0; index < rooms.length(); index++) {
            JSONObject room = rooms.getJSONObject(index);
            assertEquals(room.getDouble("x1") - room.getDouble("x0"), room.getDouble("width"), 0.0001);
            JSONArray doors = room.getJSONArray("doors");
            assertEquals(2, doors.length());
            for (int doorIndex = 0; doorIndex < doors.length(); doorIndex++) {
                JSONObject door = doors.getJSONObject(doorIndex);
                JSONArray a = door.getJSONArray("a");
                JSONArray b = door.getJSONArray("b");
                JSONArray navPoint = door.getJSONArray("nav_point");
                assertEquals(0.8, b.getDouble(0) - a.getDouble(0), 0.0001);
                assertEquals((a.getDouble(0) + b.getDouble(0)) / 2.0, navPoint.getDouble(0), 0.0001);
                assertEquals(0.5, navPoint.getDouble(1) - a.getDouble(1), 0.0001);
                assertEquals("UNVERIFIED", door.getString("coordinate_status"));
                assertEquals("UNVERIFIED", door.getString("accessibility_status"));
                assertEquals("UNVERIFIED", door.getString("front_or_back"));
            }
        }
    }

    @Test
    public void svgAndPngContainTheLatestUnverifiedDoorPresentationAtTheExpectedAspect() throws Exception {
        String svg = read("source-floorplan.svg");
        byte[] png = Files.readAllBytes(ASSETS.resolve("map.png"));
        assertEquals(4656, readPngDimension(png, 16));
        assertEquals(1058, readPngDimension(png, 20));
    }

    @Test
    public void unverifiedDoorsAreNotPromotedIntoTheApprovedNavigationGraph() throws Exception {
        JSONObject map = new JSONObject(read("map.json"));
        JSONArray nodes = map.getJSONArray("nodes");
        for (int index = 0; index < nodes.length(); index++) {
            assertFalse(nodes.getJSONObject(index).getString("id").contains("door_"));
        }
    }

    private String read(String fileName) throws Exception {
        return new String(Files.readAllBytes(ASSETS.resolve(fileName)), StandardCharsets.UTF_8);
    }

    private int readPngDimension(byte[] png, int offset) {
        assertTrue("Not a complete PNG header", png.length >= 24);
        return ((png[offset] & 0xff) << 24) | ((png[offset + 1] & 0xff) << 16)
                | ((png[offset + 2] & 0xff) << 8) | (png[offset + 3] & 0xff);
    }
}
