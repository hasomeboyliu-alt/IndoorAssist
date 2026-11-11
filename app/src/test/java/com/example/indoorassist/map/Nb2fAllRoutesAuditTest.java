package com.example.indoorassist.map;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Exhaustively protects the current formal NB B2 graph from known geometry crossings. */
public class Nb2fAllRoutesAuditTest {
    @Test
    public void everyDirectedPairIsEitherGeometryClearOrExplicitlyUnavailable() throws Exception {
        MapData map = loadNb2fMap();
        AStarPathFinder pathFinder = new AStarPathFinder();
        Nb2fRouteSafetyReviewer reviewer = new Nb2fRouteSafetyReviewer();
        int reachable = 0;
        int unavailable = 0;

        for (MapNode start : map.getNodes()) {
            for (MapNode destination : map.getNodes()) {
                if (start.getId().equals(destination.getId())) {
                    Route sameNode = pathFinder.findRoute(map, start.getId(), destination.getId());
                    assertEquals(0.0, sameNode.getTotalDistance(), 0.0);
                    assertEquals(1, sameNode.getNodes().size());
                    continue;
                }
                Route route = pathFinder.findRoute(map, start.getId(), destination.getId());
                if (route.isEmpty()) {
                    unavailable++;
                    continue;
                }
                reachable++;
                RouteSafetyReview review = reviewer.review(route);
                assertTrue(start.getId() + " -> " + destination.getId()
                                + " must not intersect a modeled obstacle",
                        review.getMinimumClearanceMeters() > 0.0);
            }
        }
        assertEquals("10 nodes remain connected in the formal geometry-clear graph", 90, reachable);
        assertEquals("3 isolated endpoints yield 66 unavailable directed pairs", 66, unavailable);
    }

    @Test
    public void knownUnsafeLegacyEdgesAreRetainedButNotTraversable() throws Exception {
        MapData map = loadNb2fMap();
        Graph graph = new Graph(map);
        assertFalse(hasNeighbor(graph, "corridor_e", "elevator_e"));
        assertFalse(hasNeighbor(graph, "water", "women_wc"));
        assertFalse(hasNeighbor(graph, "elevator_e", "men_wc"));
        assertTrue(new AStarPathFinder().findRoute(map, "men_wc", "women_wc").isEmpty());
        assertTrue(new AStarPathFinder().findRoute(map, "UNKNOWN", "water").isEmpty());
    }

    private boolean hasNeighbor(Graph graph, String from, String to) {
        for (Graph.Neighbor neighbor : graph.getNeighbors(from)) {
            if (to.equals(neighbor.getNodeId())) return true;
        }
        return false;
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
