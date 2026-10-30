package com.example.indoorassist.map;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class Nb2fRouteSafetyReviewerTest {
    @Test
    public void currentGraphRouteIsFlaggedForInsufficientClearance() throws Exception {
        MapData map = loadNb2fMap();
        Route route = new AStarPathFinder().findRoute(map, "elevator_w", "water");
        RouteSafetyReview review = new Nb2fRouteSafetyReviewer().review(route);

        assertEquals(92.507, route.getTotalDistance(), 0.001);
        assertEquals("東側樓梯", review.getNearestObstacle());
        assertTrue(review.getMinimumClearanceMeters() < Nb2fRouteSafetyReviewer.PRELIMINARY_CLEARANCE_METERS);
    }

    @Test
    public void directCandidateIsShorterButStillNotApproved() throws Exception {
        MapData map = loadNb2fMap();
        MapNode start = map.getNodeById("elevator_w");
        MapNode destination = map.getNodeById("water");
        RouteSafetyReview review = new Nb2fRouteSafetyReviewer().reviewDirectCandidate(start, destination);
        double directDistance = Math.hypot(destination.getX() - start.getX(), destination.getY() - start.getY());

        assertEquals(90.842, directDistance, 0.001);
        assertEquals("東側牆面", review.getNearestObstacle());
        assertFalse(review.meetsPreliminaryClearance(Nb2fRouteSafetyReviewer.PRELIMINARY_CLEARANCE_METERS));
    }

    private MapData loadNb2fMap() throws Exception {
        Path assets = Paths.get("src/main/assets/maps/nb2f");
        MapParser parser = new MapParser();
        MapManifest manifest = parser.parseManifest(read(assets.resolve("manifest.json")));
        return parser.parseMap(read(assets.resolve(manifest.getMapFile())), manifest.getFloor());
    }

    private String read(Path file) throws Exception {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }
}
