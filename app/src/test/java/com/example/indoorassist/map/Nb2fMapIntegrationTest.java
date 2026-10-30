package com.example.indoorassist.map;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class Nb2fMapIntegrationTest {
    @Test
    public void nb2fPackageParsesAndFindsRouteFromWestElevatorToWater() throws Exception {
        Path assets = Paths.get("src/main/assets/maps/nb2f");
        MapParser parser = new MapParser();
        MapManifest manifest = parser.parseManifest(read(assets.resolve("manifest.json")));
        MapData map = parser.parseMap(read(assets.resolve(manifest.getMapFile())), manifest.getFloor());

        assertEquals("nb2f", manifest.getPackageId());
        assertEquals(2, manifest.getFloor());
        assertEquals(92.3, map.getMapSize().getWidth(), 0.001);
        assertEquals(13.96, map.getMapSize().getHeight(), 0.001);
        assertEquals(10, map.getNodes().size());
        assertEquals(9, map.getEdges().size());
        assertNotNull(map.getNodeById("water"));

        Route route = new AStarPathFinder().findRoute(map, "elevator_w", "water");
        assertTrue(!route.isEmpty());
        assertEquals("elevator_w", route.getNodes().get(0).getId());
        assertEquals("water", route.getNodes().get(route.getNodes().size() - 1).getId());
        assertEquals(92.507, route.getTotalDistance(), 0.001);
    }

    private String read(Path file) throws Exception {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }
}
