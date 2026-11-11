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
    public void primaryNorthCorridorRouteIsCalculatedWithoutCrossingAnObstacle() throws Exception {
        MapData map = loadNb2fMap();
        Route route = new AStarPathFinder().findRoute(map, "elevator_w", "water");
        RouteSafetyReview review = new Nb2fRouteSafetyReviewer().review(route);

        assertEquals(90.954, route.getTotalDistance(), 0.001);
        assertEquals("north_corridor_w", route.getNodes().get(1).getId());
        assertEquals("north_corridor_mid", route.getNodes().get(2).getId());
        assertEquals("north_corridor_e", route.getNodes().get(3).getId());
        assertTrue("route must not cross a measured wall, pillar, or stair", review.getMinimumClearanceMeters() > 0.0);
        assertEquals("東側牆面", review.getNearestObstacle());
        assertFalse(review.meetsPreliminaryClearance(Nb2fRouteSafetyReviewer.PRELIMINARY_CLEARANCE_METERS));
    }

    @Test
    public void primaryRouteIsShorterThanTheRetainedLegacyFallback() throws Exception {
        MapData map = loadNb2fMap();
        Route primary = new AStarPathFinder().findRoute(map, "elevator_w", "water");
        double retainedLegacyDistance = 92.507;

        assertTrue(primary.getTotalDistance() < retainedLegacyDistance);
        assertEquals(1.553, retainedLegacyDistance - primary.getTotalDistance(), 0.001);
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

    @Test
    public void svgDerivedQColumnsAreReviewedAsObstacles() {
        MapNode north = new MapNode("north", "north", 24.85, 8.0, 2, "path");
        MapNode south = new MapNode("south", "south", 24.85, 10.0, 2, "path");
        RouteSafetyReview review = new Nb2fRouteSafetyReviewer().reviewDirectCandidate(north, south);

        assertEquals(0.0, review.getMinimumClearanceMeters(), 0.0);
        assertEquals("Q3", review.getNearestObstacle());
    }

    @Test
    public void knownEastElevatorOpeningIsNotModeledAsSolidNorthWall() {
        MapNode opening = new MapNode("opening", "opening", 83.685, 0.0, 2, "path");
        MapNode corridorSide = new MapNode("corridor", "corridor", 83.685, 1.7, 2, "path");
        RouteSafetyReview review = new Nb2fRouteSafetyReviewer().reviewDirectCandidate(opening, corridorSide);

        assertTrue("The SVG opening must not be treated as continuous north wall",
                review.getMinimumClearanceMeters() > 0.0);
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
