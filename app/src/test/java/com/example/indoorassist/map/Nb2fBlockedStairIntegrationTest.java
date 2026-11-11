package com.example.indoorassist.map;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Keeps the blocked stair geometry, the retained flat parts, and the reviewer aligned. */
public class Nb2fBlockedStairIntegrationTest {
    @Test
    public void blockedStairsMatchTheDeclaredStairPartitions() throws Exception {
        JSONObject root = new JSONObject(readSource());
        assertEquals("B2", root.getJSONObject("meta").getString("test_floor"));
        JSONObject west = zone(root, "stair_w");
        JSONObject east = zone(root, "stair_e");
        JSONObject blockWest = zone(root, "block_w");
        JSONObject blockEast = zone(root, "block_e");

        assertBlockedPartition(west, blockWest, 12.66, 16.83, 16.83, 25.66);
        assertBlockedPartition(east, blockEast, 79.46, 84.2, 71.2, 79.46);
        assertEquals("stair_out_of_scope", blockWest.getString("kind_detail"));
        assertEquals("stair_out_of_scope", blockEast.getString("kind_detail"));
        assertEquals("UNDER_STAIR_PASSAGE_CANDIDATE", west.getString("area_classification"));
        assertEquals("UNDER_STAIR_PASSAGE_CANDIDATE", east.getString("area_classification"));
        assertEquals(1.8, west.getDouble("minimum_headroom_m_approx"), 0.0001);
        assertEquals(1.8, east.getDouble("minimum_headroom_m_approx"), 0.0001);
    }

    @Test
    public void reviewerBlocksOnlyTheExplicitFlightsAndRetainsFlatParts() {
        Nb2fRouteSafetyReviewer reviewer = new Nb2fRouteSafetyReviewer();
        assertBlocked(reviewer, 16.83, 5.75, 25.66, 5.75, "block_w");
        assertBlocked(reviewer, 71.2, 5.55, 79.46, 5.55, "block_e");
        assertClear(reviewer, 12.66, 5.75, 16.82, 5.75);
        assertClear(reviewer, 79.47, 5.55, 84.2, 5.55);
    }

    private void assertBlocked(Nb2fRouteSafetyReviewer reviewer, double x1, double y1,
            double x2, double y2, String name) {
        RouteSafetyReview review = reviewer.reviewDirectCandidate(node("a", x1, y1), node("b", x2, y2));
        assertEquals(0.0, review.getMinimumClearanceMeters(), 0.0);
        assertTrue(review.getNearestObstacle().contains(name));
    }

    private void assertClear(Nb2fRouteSafetyReviewer reviewer, double x1, double y1,
            double x2, double y2) {
        RouteSafetyReview review = reviewer.reviewDirectCandidate(node("a", x1, y1), node("b", x2, y2));
        assertTrue("walkable_part must not be treated as blocked", review.getMinimumClearanceMeters() > 0.0);
    }

    private MapNode node(String id, double x, double y) {
        return new MapNode(id, id, x, y, 2, "path");
    }

    private void assertBlockedPartition(JSONObject stair, JSONObject block, double walkableStart,
            double walkableEnd, double expectedBlockStart, double expectedBlockEnd) throws Exception {
        JSONArray walkable = stair.getJSONArray("walkable_part");
        assertEquals(expectedBlockStart, block.getDouble("x"), 0.0001);
        assertEquals(expectedBlockEnd, block.getDouble("x") + block.getDouble("w"), 0.0001);
        assertEquals(walkableStart, walkable.getDouble(0), 0.0001);
        assertEquals(walkableEnd, walkable.getDouble(1), 0.0001);
        assertEquals(stair.getDouble("y"), block.getDouble("y"), 0.0001);
        assertEquals(stair.getDouble("h"), block.getDouble("h"), 0.0001);
    }

    private JSONObject zone(JSONObject root, String id) throws Exception {
        JSONArray zones = root.getJSONArray("zones");
        for (int index = 0; index < zones.length(); index++) {
            JSONObject zone = zones.getJSONObject(index);
            if (id.equals(zone.getString("id"))) return zone;
        }
        throw new AssertionError("Missing zone " + id);
    }

    private String readSource() throws Exception {
        Path source = Paths.get("src/main/assets/maps/nb2f/source-floorplan.json");
        return new String(Files.readAllBytes(source), StandardCharsets.UTF_8);
    }
}
