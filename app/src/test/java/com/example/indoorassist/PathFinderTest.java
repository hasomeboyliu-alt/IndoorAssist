package com.example.indoorassist;

import com.example.indoorassist.map.Floor;
import com.example.indoorassist.map.MapEdge;
import com.example.indoorassist.map.MapNode;
import com.example.indoorassist.map.PathFinder;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class PathFinderTest {
    @Test
    public void findShortestPathReturnsLowestDistanceRoute() {
        Floor floor = new Floor(
                "1F",
                "一樓",
                Arrays.asList(
                        new MapNode("entrance", "入口", 0, 0, 1, "entrance"),
                        new MapNode("hallway", "走廊", 1, 0, 1, "hallway"),
                        new MapNode("room_101", "101 教室", 2, 0, 1, "room"),
                        new MapNode("detour", "繞路點", 1, 1, 1, "hallway")
                ),
                Arrays.asList(
                        new MapEdge("entrance", "hallway", 4, "hallway", true),
                        new MapEdge("hallway", "room_101", 3, "hallway", true),
                        new MapEdge("entrance", "detour", 2, "hallway", true),
                        new MapEdge("detour", "room_101", 20, "hallway", true)
                )
        );

        PathFinder pathFinder = new PathFinder();
        List<MapNode> path = pathFinder.findShortestPath(floor, "entrance", "room_101");

        assertEquals(3, path.size());
        assertEquals("entrance", path.get(0).getId());
        assertEquals("hallway", path.get(1).getId());
        assertEquals("room_101", path.get(2).getId());
        assertEquals(7.0, pathFinder.calculateDistance(floor, path), 0.01);
    }
}
