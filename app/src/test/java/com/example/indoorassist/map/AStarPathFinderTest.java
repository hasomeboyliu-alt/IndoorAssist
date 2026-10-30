package com.example.indoorassist.map;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class AStarPathFinderTest {
    @Test
    public void findRouteReturnsExpectedHomeTestRoute() {
        Route route = new AStarPathFinder().findRoute(createHomeTestMap(), "A", "D");

        assertEquals(4, route.getNodes().size());
        assertEquals("A", route.getNodes().get(0).getId());
        assertEquals("B", route.getNodes().get(1).getId());
        assertEquals("C", route.getNodes().get(2).getId());
        assertEquals("D", route.getNodes().get(3).getId());
        assertEquals(8.0, route.getTotalDistance(), 0.001);
    }

    @Test
    public void findRouteReturnsSingleNodeWhenStartEqualsDestination() {
        Route route = new AStarPathFinder().findRoute(createHomeTestMap(), "A", "A");

        assertEquals(1, route.getNodes().size());
        assertEquals("A", route.getNodes().get(0).getId());
        assertEquals(0.0, route.getTotalDistance(), 0.001);
    }

    @Test
    public void findRouteReturnsEmptyRouteWhenDestinationCannotBeReached() {
        MapData mapData = new MapData(
                "one_way",
                new MapSize(2.0, 2.0, "meter"),
                new MapCoordinateSystem("bottom_left"),
                Arrays.asList(
                        new MapNode("A", "A", 0.0, 0.0, 1, "path"),
                        new MapNode("B", "B", 1.0, 0.0, 1, "path")
                ),
                Collections.singletonList(new MapEdge("A", "B", 1.0, false))
        );

        Route route = new AStarPathFinder().findRoute(mapData, "B", "A");

        assertTrue(route.isEmpty());
        assertEquals(0.0, route.getTotalDistance(), 0.001);
    }

    @Test
    public void findRouteReturnsEmptyRouteForUnknownNode() {
        Route route = new AStarPathFinder().findRoute(createHomeTestMap(), "A", "UNKNOWN");

        assertTrue(route.isEmpty());
        assertTrue(new AStarPathFinder().findRoute(createHomeTestMap(), "UNKNOWN", "A").isEmpty());
        assertTrue(new AStarPathFinder().findRoute(createHomeTestMap(), null, "A").isEmpty());
    }

    private MapData createHomeTestMap() {
        return new MapData(
                "home_test",
                new MapSize(6.0, 8.0, "meter"),
                new MapCoordinateSystem("bottom_left"),
                Arrays.asList(
                        new MapNode("A", "入口", 1.0, 1.0, 1, "entrance"),
                        new MapNode("B", "走道", 1.0, 3.0, 1, "path"),
                        new MapNode("C", "客廳中央", 3.0, 3.0, 1, "path"),
                        new MapNode("D", "目的地", 3.0, 7.0, 1, "destination")
                ),
                Arrays.asList(
                        new MapEdge("A", "B", 2.0, true),
                        new MapEdge("B", "C", 2.0, true),
                        new MapEdge("C", "D", 4.0, true)
                )
        );
    }
}
