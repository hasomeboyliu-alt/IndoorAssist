package com.example.indoorassist.navigation.nbb2;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class NbB2RouteGuidanceTest {
    @Test public void choosesNearbyReferenceButNeverTheFinalDestination() {
        NbB2Destination target = destination("target", "國際會議廳", 10, 5);
        NbB2Destination reference = destination("nb203", "NB203 前門", 10, 0);
        NbB2Route route = route(target, point(0, 0), point(10, 0), point(10, 5));
        NbB2RouteGuidance.Plan plan = NbB2RouteGuidance.create(route,
                new NbB2DestinationData("nb_b2", Arrays.asList(target, reference), Collections.emptyList()));
        assertEquals("NB203 前門", plan.steps.get(0).referenceName);
        assertEquals(null, plan.steps.get(1).referenceName);
        assertFalse(plan.steps.get(1).spoken(5).contains("國際會議廳附近"));
    }

    @Test public void compactsShortMiddleSegmentAndMakesSummary() {
        NbB2Destination target = destination("target", "目的地", 8, 4);
        NbB2Route route = route(target, point(0, 0), point(4, 0), point(5, 0), point(8, 4));
        NbB2RouteGuidance.Plan plan = NbB2RouteGuidance.create(route,
                new NbB2DestinationData("nb_b2", Collections.singletonList(target), Collections.emptyList()));
        assertEquals(1, plan.steps.size());
        assertTrue(plan.summary.contains("全程約"));
        assertTrue(plan.summary.contains("共1段"));
    }

    @Test public void westElevatorToNb202BackDoorUsesTheAuthoritativeGrid() throws Exception {
        File root = new File("src/main/assets/data/maps/nb-b2");
        NbB2DestinationData data = new NbB2DestinationParser().parse(new String(
                Files.readAllBytes(new File(root, "destinations-confirmed.json").toPath()), StandardCharsets.UTF_8));
        NbB2PngLuminanceDecoder.Image image = NbB2PngLuminanceDecoder.decode(
                Files.readAllBytes(new File(root, "nb2f-grid-draw.png").toPath()));
        NbB2Route route = new NbB2GridAStar(NbB2GridMap.fromLuminance(image.width, image.height, image.luminance), data)
                .route("NB202-W", .5d, 1.7d);
        NbB2RouteGuidance.Plan plan = NbB2RouteGuidance.create(route, data);
        assertTrue(route.lengthM > 10d);
        assertTrue(plan.summary.contains("NB202 後門（西側）"));
        System.out.println("西側電梯 → NB202 後門 | " + String.format(java.util.Locale.TAIWAN, "%.2f", route.lengthM)
                + "m | " + plan.summary);
    }

    private static NbB2Route route(NbB2Destination destination, NbB2GridMap.Point... points) {
        return new NbB2Route(destination, Arrays.asList(points), 15d, 0d, 15d, Collections.emptyList());
    }
    private static NbB2GridMap.Point point(double x, double y) { return new NbB2GridMap.Point(x, y); }
    private static NbB2Destination destination(String id, String name, double x, double y) {
        return new NbB2Destination(id, name, "出入口", "", x, y, false);
    }
}
