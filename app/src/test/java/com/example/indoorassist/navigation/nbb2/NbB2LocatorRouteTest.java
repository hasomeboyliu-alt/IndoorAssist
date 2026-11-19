package com.example.indoorassist.navigation.nbb2;

import org.junit.BeforeClass;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.Assert.assertNotNull;

/** Regression coverage for the shared QR/landmark success path before the activity opens navigation. */
public class NbB2LocatorRouteTest {
    private static NbB2GridAStar planner;

    @BeforeClass public static void loadPlanner() throws Exception {
        File root = new File("src/main/assets/data/maps/nb-b2");
        String destinations = new String(Files.readAllBytes(new File(root, "destinations-confirmed.json").toPath()), StandardCharsets.UTF_8);
        NbB2DestinationData data = new NbB2DestinationParser().parse(destinations);
        NbB2PngLuminanceDecoder.Image image = NbB2PngLuminanceDecoder.decode(
                Files.readAllBytes(new File(root, "nb2f-grid-draw.png").toPath()));
        planner = new NbB2GridAStar(NbB2GridMap.fromLuminance(image.width, image.height, image.luminance), data);
    }

    @Test public void qrAndNullYawLandmarkStartsCanReachCoreDestinations() {
        // Q01 is a confirmed QR start. P031/P036 have no yaw in the v2 index, so use the
        // documented safe fallback while retaining their measured x/y values.
        assertCoreRoutes("Q01", 4.64, .50);
        assertCoreRoutes("P031", 65.8, 3.4);
        assertCoreRoutes("P036", 84.8, 5.3);
    }

    private static void assertCoreRoutes(String label, double x, double y) {
        assertNotNull(label + " conference", planner.route("國際會議廳入口（樓梯）", x, y));
        assertNotNull(label + " nearest elevator", planner.nearestInGroup("電梯", x, y));
        assertNotNull(label + " nearest exit", planner.nearestInGroup("出口", x, y));
        assertNotNull(label + " NB202 west", planner.route("NB202-W", x, y));
    }
}
