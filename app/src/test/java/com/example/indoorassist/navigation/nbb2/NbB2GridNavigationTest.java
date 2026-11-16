package com.example.indoorassist.navigation.nbb2;

import org.junit.BeforeClass;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.Set;


import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class NbB2GridNavigationTest {
    private static NbB2DestinationData data;
    private static NbB2GridMap grid;
    private static NbB2GridAStar planner;

    @BeforeClass public static void loadConfirmedAssets() throws Exception {
        File root = new File("src/main/assets/data/maps/nb-b2");
        data = new NbB2DestinationParser().parse(new String(Files.readAllBytes(new File(root, "destinations-confirmed.json").toPath()), StandardCharsets.UTF_8));
        NbB2PngLuminanceDecoder.Image image = NbB2PngLuminanceDecoder.decode(Files.readAllBytes(new File(root, "nb2f-grid-draw.png").toPath()));
        grid = NbB2GridMap.fromLuminance(image.width, image.height, image.luminance);
        planner = new NbB2GridAStar(grid, data);
    }

    @Test public void confirmedDestinationDataHasExpectedCountsAndIds() {
        assertEquals(24, data.destinations.size());
        Set<String> ids = new HashSet<>(); int hazards = 0, externalPlaces = 0;
        for (NbB2Destination destination : data.destinations) { assertTrue(ids.add(destination.id)); if (destination.hazard) hazards++; }
        for (NbB2ExternalPlace external : data.externalPlaces) externalPlaces += external.places.size();
        assertEquals(2, hazards); assertEquals(2, data.externalPlaces.size()); assertEquals(8, externalPlaces);
    }

    @Test public void everyNavigationPointIsNotBlackInTheAuthoritativeRaster() {
        for (NbB2Destination destination : data.destinations) assertFalse(destination.id, grid.isRawObstacle(destination.x, destination.y));
    }

    @Test public void routesMatchFieldReferenceLengthsAndResolutionRules() {
        NbB2Route conference = planner.route("國際會議廳入口（樓梯）", 4.64, .5);
        assertRoute(conference, 38d); printRoute("NB201-W -> 國際會議廳入口（樓梯）", conference); assertTrue(conference.instructions.get(conference.instructions.size() - 1).contains("抵達"));
        NbB2Route westElevator = planner.nearestInGroup("電梯", 15.1, .5);
        assertNotNull(westElevator); assertEquals("電梯口", westElevator.destination.id); assertRoute(westElevator, 15d); printRoute("NB202-W -> 電梯（就近）", westElevator);
        NbB2Route eastElevator = planner.nearestInGroup("電梯", 65.95, .5);
        assertNotNull(eastElevator); assertEquals("電梯", eastElevator.destination.id); assertRoute(eastElevator, 18d); printRoute("NB206-E -> 電梯（就近）", eastElevator);
        NbB2Route volleyball = planner.routeToPlace("排球場", 65.95, .5);
        assertNotNull(volleyball); assertEquals("電梯口", volleyball.destination.id); assertRoute(volleyball, 65d); printRoute("NB206-E -> 排球場", volleyball);
        NbB2Route library = planner.routeToPlace("圖書館", 4.64, .5);
        assertNotNull(library); assertEquals("電梯", library.destination.id); assertRoute(library, 79d); printRoute("NB201-W -> 圖書館", library);
    }

    private static void assertRoute(NbB2Route route, double expectedLength) { assertNotNull(route); assertTrue("length=" + route.lengthM, Math.abs(route.lengthM - expectedLength) <= 1.5d); }
    private static void printRoute(String label, NbB2Route route) {
        StringBuilder turns = new StringBuilder();
        for (NbB2GridMap.Point point : route.points) turns.append(String.format(java.util.Locale.US, "(%.2f,%.2f) ", point.x, point.y));
        System.out.println(label + " | length=" + String.format(java.util.Locale.US, "%.2f", route.lengthM)
                + "m | turns=" + turns + "| steps=" + String.join(" / ", route.instructions));
    }
}
